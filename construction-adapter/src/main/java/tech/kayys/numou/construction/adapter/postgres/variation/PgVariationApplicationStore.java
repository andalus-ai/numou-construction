package tech.kayys.numou.construction.adapter.postgres.variation;

import io.smallrye.mutiny.Uni;
import io.vertx.mutiny.sqlclient.Row;
import io.vertx.mutiny.sqlclient.SqlConnection;
import io.vertx.mutiny.sqlclient.Tuple;
import tech.kayys.numou.construction.domain.contract.ContractValue;
import tech.kayys.numou.construction.domain.variation.ContractVariationValuationSnapshot;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Objects;
import java.util.UUID;

/**
 * Transaction-bound PostgreSQL persistence primitives for variation valuation.
 *
 * <p>This class never acquires a connection or starts a transaction. The caller
 * must pass the SqlConnection owned by PgTransactionalCommandRunner and invoke
 * every operation in that same transaction. A failed insert after the balance
 * compare-and-set must fail the enclosing transaction so both writes roll back.</p>
 *
 * <p>Contract/change-order lifecycle loading, authorization, and item valuation
 * remain the responsibility of the complete application workflow.</p>
 */
public final class PgVariationApplicationStore {
    private static final String INITIALIZE = """
            INSERT INTO construction_contract_variation_balance
                (tenant_id, project_id, contract_id, original_amount, effective_amount,
                 currency_code, revision)
            VALUES ($1, $2, $3, $4, $4, $5, 0)
            ON CONFLICT (tenant_id, contract_id) DO NOTHING
            """;

    private static final String SELECT_BALANCE = """
            SELECT project_id, original_amount, effective_amount, currency_code, revision
              FROM construction_contract_variation_balance
             WHERE tenant_id = $1 AND contract_id = $2
             FOR UPDATE
            """;

    private static final String ADVANCE_BALANCE = """
            UPDATE construction_contract_variation_balance
               SET effective_amount = $7, revision = revision + 1, updated_at = $8
             WHERE tenant_id = $1 AND project_id = $2 AND contract_id = $3
               AND revision = $4 AND effective_amount = $5 AND currency_code = $6
            """;

    private static final String INSERT_VALUATION = """
            INSERT INTO construction_contract_variation_valuation
                (tenant_id, project_id, contract_id, change_order_id, valuation_revision,
                 contract_revision, actor_id, original_amount, signed_adjustment,
                 revised_amount, currency_code, applied_at)
            VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11, $12)
            """;

    private static final String INSERT_ITEM = """
            INSERT INTO construction_contract_variation_valuation_item
                (tenant_id, change_order_id, item_id, ordinal)
            VALUES ($1, $2, $3, $4)
            """;

    private final SqlConnection connection;

    public PgVariationApplicationStore(SqlConnection connection) {
        this.connection = Objects.requireNonNull(connection, "connection");
    }

    /**
     * Seeds the effective-value ledger from a contract's immutable original
     * value. Repeated calls are safe only when project, amount and currency match.
     */
    public Uni<Void> initializeBalance(String tenantId, UUID projectId, UUID contractId,
                                       ContractValue originalValue) {
        requireText(tenantId, "tenantId");
        Objects.requireNonNull(projectId, "projectId");
        Objects.requireNonNull(contractId, "contractId");
        Objects.requireNonNull(originalValue, "originalValue");
        return connection.preparedQuery(INITIALIZE)
                .execute(Tuple.of(tenantId, projectId, contractId, originalValue.amount(),
                        originalValue.currency().getCurrencyCode()))
                .flatMap(ignored -> connection.preparedQuery(SELECT_BALANCE)
                        .execute(Tuple.of(tenantId, contractId)))
                .map(rows -> {
                    if (!rows.iterator().hasNext()) {
                        throw new IllegalStateException("Variation balance was not initialized");
                    }
                    Row row = rows.iterator().next();
                    // Initialization is an idempotent seed operation. Once variations
                    // have advanced effective_amount/revision, a retry must still succeed
                    // when the immutable original contract facts match.
                    boolean sameOriginal = projectId.equals(row.getUUID("project_id"))
                            && originalValue.amount().compareTo(row.getBigDecimal("original_amount")) == 0
                            && originalValue.currency().getCurrencyCode().equals(row.getString("currency_code").trim());
                    if (!sameOriginal) {
                        throw new IllegalStateException(
                                "Existing variation balance does not match the contract's original value");
                    }
                    return (Void) null;
                });
    }

    /**
     * Advances effective contract value and appends immutable valuation/item
     * rows. expectedContractRevision is a CAS token distinct from the valuation
     * revision. Caller must execute this method inside one transaction.
     */
    public Uni<Void> appendAppliedValuation(String tenantId, UUID projectId, UUID contractId,
                                            UUID actorId, long expectedContractRevision,
                                            ContractVariationValuationSnapshot snapshot) {
        requireText(tenantId, "tenantId");
        Objects.requireNonNull(projectId, "projectId");
        Objects.requireNonNull(contractId, "contractId");
        Objects.requireNonNull(actorId, "actorId");
        Objects.requireNonNull(snapshot, "snapshot");
        if (expectedContractRevision < 0) {
            throw new IllegalArgumentException("Expected contract revision cannot be negative");
        }
        ContractValue original = snapshot.originalContractValue();
        ContractValue revised = snapshot.revisedContractValue();
        if (!original.currency().equals(revised.currency())
                || original.amount().add(snapshot.signedAdjustment()).compareTo(revised.amount()) != 0) {
            throw new IllegalArgumentException("Variation valuation is internally inconsistent");
        }
        OffsetDateTime appliedAt = toOffsetDateTime(snapshot.appliedAt());
        return connection.preparedQuery(ADVANCE_BALANCE)
                .execute(Tuple.tuple()
                        .addValue(tenantId).addValue(projectId).addValue(contractId)
                        .addValue(expectedContractRevision).addValue(original.amount())
                        .addValue(original.currency().getCurrencyCode()).addValue(revised.amount())
                        .addValue(appliedAt))
                .flatMap(updated -> {
                    if (updated.rowCount() != 1) {
                        return Uni.createFrom().failure(new IllegalStateException(
                                "Contract variation balance changed; reload and retry"));
                    }
                    return connection.preparedQuery(INSERT_VALUATION)
                            .execute(Tuple.tuple()
                                    .addValue(tenantId).addValue(projectId).addValue(contractId)
                                    .addValue(snapshot.variationId()).addValue(snapshot.revision())
                                    .addValue(expectedContractRevision + 1).addValue(actorId)
                                    .addValue(original.amount()).addValue(snapshot.signedAdjustment())
                                    .addValue(revised.amount()).addValue(revised.currency().getCurrencyCode())
                                    .addValue(appliedAt))
                            .flatMap(ignored -> insertItems(tenantId, snapshot, 0));
                });
    }

    private Uni<Void> insertItems(String tenantId, ContractVariationValuationSnapshot snapshot, int index) {
        if (index >= snapshot.variationItemIds().size()) {
            return Uni.createFrom().voidItem();
        }
        return connection.preparedQuery(INSERT_ITEM)
                .execute(Tuple.of(tenantId, snapshot.variationId(), snapshot.variationItemIds().get(index), index))
                .flatMap(ignored -> insertItems(tenantId, snapshot, index + 1));
    }

    private static OffsetDateTime toOffsetDateTime(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }

    private static void requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " is required");
        }
    }
}
