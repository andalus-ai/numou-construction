package tech.kayys.numou.construction.adapter.postgres.variation;

import io.smallrye.mutiny.Uni;
import io.vertx.mutiny.sqlclient.Row;
import io.vertx.mutiny.sqlclient.RowSet;
import io.vertx.mutiny.sqlclient.SqlConnection;
import io.vertx.mutiny.sqlclient.Tuple;
import tech.kayys.numou.construction.domain.contract.ContractParty;
import tech.kayys.numou.construction.domain.contract.ContractPartyRole;
import tech.kayys.numou.construction.domain.contract.ContractStatus;
import tech.kayys.numou.construction.domain.contract.ContractValue;
import tech.kayys.numou.construction.domain.contract.ConstructionContract;
import tech.kayys.numou.construction.domain.contract.ConstructionContractId;
import tech.kayys.numou.construction.domain.variation.ChangeOrder;
import tech.kayys.numou.construction.domain.variation.ChangeOrderId;
import tech.kayys.numou.construction.domain.variation.ChangeOrderItem;
import tech.kayys.numou.construction.domain.variation.ChangeOrderItemId;
import tech.kayys.numou.construction.domain.variation.ChangeOrderStatus;
import tech.kayys.numou.construction.domain.variation.ChangeOrderType;
import tech.kayys.numou.construction.domain.variation.VariationType;

import java.util.ArrayList;
import java.util.Currency;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Transaction-bound persistence for canonical construction contract and variation
 * aggregates. The supplied connection is owned by the caller; this class never
 * obtains a connection from a pool.
 *
 * <p>Every read is tenant-scoped and locks the aggregate row. Revision-aware writes
 * use compare-and-set predicates so stale commands fail rather than overwrite state.
 * Authorization and trusted tenant-context establishment remain application duties.</p>
 */
public final class PgConstructionVariationAggregateStore {
    private static final String SELECT_CONTRACT_FOR_UPDATE = """
            SELECT project_id, contract_number, title,
                   client_organization_ref_id, client_name, client_role,
                   contractor_organization_ref_id, contractor_name, contractor_role,
                   original_amount, currency_code, status, aggregate_revision
              FROM construction_contract
             WHERE tenant_id = $1 AND project_id = $2 AND contract_id = $3
             FOR UPDATE
            """;

    private static final String INSERT_CONTRACT = """
            INSERT INTO construction_contract
                (tenant_id, project_id, contract_id, contract_number, title,
                 client_organization_ref_id, client_name, client_role,
                 contractor_organization_ref_id, contractor_name, contractor_role,
                 original_amount, currency_code, status, aggregate_revision)
            VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11, $12, $13, $14, 0)
            """;

    private static final String UPDATE_CONTRACT_STATUS = """
            UPDATE construction_contract
               SET status = $5, aggregate_revision = aggregate_revision + 1, updated_at = now()
             WHERE tenant_id = $1 AND project_id = $2 AND contract_id = $3
               AND aggregate_revision = $4
            """;

    private static final String SELECT_CHANGE_ORDER_FOR_UPDATE = """
            SELECT co.project_id, co.contract_id, co.order_number, co.title,
                   co.change_order_type, co.reason, co.status, co.aggregate_revision
              FROM construction_change_order co
              JOIN construction_contract c
                ON c.tenant_id = co.tenant_id
               AND c.project_id = co.project_id
               AND c.contract_id = co.contract_id
             WHERE co.tenant_id = $1 AND co.project_id = $2
               AND co.contract_id = $3 AND co.change_order_id = $4
             FOR UPDATE OF co
            """;

    private static final String INSERT_CHANGE_ORDER = """
            INSERT INTO construction_change_order
                (tenant_id, project_id, contract_id, change_order_id, order_number,
                 title, change_order_type, status, reason, aggregate_revision)
            VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, 0)
            """;

    private static final String UPDATE_CHANGE_ORDER_STATE = """
            UPDATE construction_change_order
               SET status = $6, reason = $7,
                   aggregate_revision = aggregate_revision + 1, updated_at = now()
             WHERE tenant_id = $1 AND project_id = $2 AND contract_id = $3
               AND change_order_id = $4 AND aggregate_revision = $5
            """;

    private static final String SELECT_ITEMS = """
            SELECT item_id, boq_item_id, variation_type, quantity_delta, unit_rate,
                   quantity_unit, currency_code, justification
              FROM construction_change_order_item
             WHERE tenant_id = $1 AND project_id = $2
               AND contract_id = $3 AND change_order_id = $4
             ORDER BY created_at, item_id
             FOR UPDATE
            """;

    private static final String INSERT_ITEM = """
            INSERT INTO construction_change_order_item
                (tenant_id, project_id, contract_id, change_order_id, item_id,
                 boq_item_id, variation_type, quantity_delta, unit_rate,
                 quantity_unit, currency_code, justification)
            VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11, $12)
            """;

    private final SqlConnection connection;

    public PgConstructionVariationAggregateStore(SqlConnection connection) {
        this.connection = Objects.requireNonNull(connection, "connection");
    }

    public Uni<Optional<Versioned<ConstructionContract>>> loadContractForUpdate(
            String tenantId, UUID projectId, UUID contractId) {
        requireTenant(tenantId);
        Objects.requireNonNull(projectId, "projectId");
        Objects.requireNonNull(contractId, "contractId");
        return connection.preparedQuery(SELECT_CONTRACT_FOR_UPDATE)
                .execute(Tuple.of(tenantId, projectId, contractId))
                .map(rows -> first(rows).map(row -> new Versioned<>(mapContract(row, contractId),
                        row.getLong("aggregate_revision"))));
    }

    public Uni<Void> insertContract(String tenantId, ConstructionContract contract) {
        requireTenant(tenantId);
        Objects.requireNonNull(contract, "contract");
        return connection.preparedQuery(INSERT_CONTRACT)
                .execute(Tuple.of(tenantId, contract.projectId(), contract.id().value(),
                        contract.contractNumber(), contract.title(),
                        contract.client().organizationRefId(), contract.client().name(),
                        contract.client().role().name(),
                        contract.contractor().organizationRefId(), contract.contractor().name(),
                        contract.contractor().role().name(), contract.originalValue().amount(),
                        contract.originalValue().currency().getCurrencyCode(), contract.status().name()))
                .flatMap(rows -> requireOne(rows, "Contract insert"));
    }

    public Uni<Boolean> updateContractStatus(String tenantId, UUID projectId, UUID contractId,
                                             long expectedRevision, ConstructionContract contract) {
        requireTenant(tenantId);
        Objects.requireNonNull(contract, "contract");
        requireIdentity(contract.id().value(), contract.projectId(), projectId, contractId);
        return connection.preparedQuery(UPDATE_CONTRACT_STATUS)
                .execute(Tuple.of(tenantId, projectId, contractId, expectedRevision, contract.status().name()))
                .map(rows -> rows.rowCount() == 1);
    }

    public Uni<Optional<Versioned<ChangeOrder>>> loadChangeOrderForUpdate(
            String tenantId, UUID projectId, UUID contractId, UUID changeOrderId) {
        requireTenant(tenantId);
        Objects.requireNonNull(projectId, "projectId");
        Objects.requireNonNull(contractId, "contractId");
        Objects.requireNonNull(changeOrderId, "changeOrderId");
        return connection.preparedQuery(SELECT_CHANGE_ORDER_FOR_UPDATE)
                .execute(Tuple.of(tenantId, projectId, contractId, changeOrderId))
                .map(rows -> first(rows).map(row -> new Versioned<>(mapChangeOrder(row, changeOrderId),
                        row.getLong("aggregate_revision"))));
    }

    public Uni<Void> insertChangeOrder(String tenantId, ChangeOrder changeOrder) {
        requireTenant(tenantId);
        Objects.requireNonNull(changeOrder, "changeOrder");
        return connection.preparedQuery(INSERT_CHANGE_ORDER)
                .execute(Tuple.of(tenantId, changeOrder.projectId(), changeOrder.contractId(),
                        changeOrder.id().value(), changeOrder.orderNumber(), changeOrder.title(),
                        changeOrder.type().name(), changeOrder.status().name(), changeOrder.reason()))
                .flatMap(rows -> requireOne(rows, "Change-order insert"));
    }

    public Uni<Boolean> updateChangeOrderState(String tenantId, UUID projectId, UUID contractId,
                                                long expectedRevision, ChangeOrder changeOrder) {
        requireTenant(tenantId);
        Objects.requireNonNull(changeOrder, "changeOrder");
        if (!projectId.equals(changeOrder.projectId()) || !contractId.equals(changeOrder.contractId())) {
            throw new IllegalArgumentException("Change order project/contract identity does not match update scope");
        }
        return connection.preparedQuery(UPDATE_CHANGE_ORDER_STATE)
                .execute(Tuple.of(tenantId, projectId, contractId, changeOrder.id().value(),
                        expectedRevision, changeOrder.status().name(), changeOrder.reason()))
                .map(rows -> rows.rowCount() == 1);
    }

    public Uni<List<ChangeOrderItem>> loadItemsForUpdate(String tenantId, UUID projectId,
                                                          UUID contractId, UUID changeOrderId) {
        requireTenant(tenantId);
        Objects.requireNonNull(projectId, "projectId");
        Objects.requireNonNull(contractId, "contractId");
        Objects.requireNonNull(changeOrderId, "changeOrderId");
        return connection.preparedQuery(SELECT_ITEMS)
                .execute(Tuple.of(tenantId, projectId, contractId, changeOrderId))
                .map(rows -> {
                    List<ChangeOrderItem> items = new ArrayList<>();
                    for (Row row : rows) items.add(mapItem(row, changeOrderId));
                    return List.copyOf(items);
                });
    }

    public Uni<Void> insertItem(String tenantId, UUID projectId, UUID contractId,
                                UUID changeOrderId, ChangeOrderItem item) {
        requireTenant(tenantId);
        Objects.requireNonNull(item, "item");
        if (!changeOrderId.equals(item.changeOrderId())) {
            throw new IllegalArgumentException("Variation item belongs to a different change order");
        }
        return connection.preparedQuery(INSERT_ITEM)
                .execute(Tuple.of(tenantId, projectId, contractId, changeOrderId, item.id().value(),
                        item.boqItemId(), item.variationType().name(), item.quantityDelta(), item.unitRate(),
                        item.quantityUnit(), item.currency() == null ? null : item.currency().getCurrencyCode(),
                        item.justification()))
                .flatMap(rows -> requireOne(rows, "Variation item insert"));
    }

    private static ConstructionContract mapContract(Row row, UUID contractId) {
        ContractParty client = new ContractParty(row.getUUID("client_organization_ref_id"),
                row.getString("client_name"), ContractPartyRole.valueOf(row.getString("client_role")));
        ContractParty contractor = new ContractParty(row.getUUID("contractor_organization_ref_id"),
                row.getString("contractor_name"), ContractPartyRole.valueOf(row.getString("contractor_role")));
        ContractValue value = new ContractValue(row.getBigDecimal("original_amount"),
                Currency.getInstance(row.getString("currency_code").trim()));
        return ConstructionContract.reconstitute(ConstructionContractId.of(contractId),
                row.getUUID("project_id"), row.getString("contract_number"), row.getString("title"),
                client, contractor, value, ContractStatus.valueOf(row.getString("status")));
    }

    private static ChangeOrder mapChangeOrder(Row row, UUID changeOrderId) {
        return ChangeOrder.reconstitute(ChangeOrderId.of(changeOrderId), row.getUUID("project_id"),
                row.getUUID("contract_id"), row.getString("order_number"), row.getString("title"),
                ChangeOrderType.valueOf(row.getString("change_order_type")), row.getString("reason"),
                ChangeOrderStatus.valueOf(row.getString("status")));
    }

    private static ChangeOrderItem mapItem(Row row, UUID changeOrderId) {
        String currencyCode = row.getString("currency_code");
        return ChangeOrderItem.reconstitute(ChangeOrderItemId.of(row.getUUID("item_id")), changeOrderId,
                row.getUUID("boq_item_id"), VariationType.valueOf(row.getString("variation_type")),
                row.getBigDecimal("quantity_delta"), row.getBigDecimal("unit_rate"),
                row.getString("quantity_unit"),
                currencyCode == null ? null : Currency.getInstance(currencyCode.trim()),
                row.getString("justification"));
    }

    private static Optional<Row> first(RowSet<Row> rows) {
        return rows.iterator().hasNext() ? Optional.of(rows.iterator().next()) : Optional.empty();
    }

    private static Uni<Void> requireOne(RowSet<Row> rows, String operation) {
        return rows.rowCount() == 1 ? Uni.createFrom().voidItem()
                : Uni.createFrom().failure(new IllegalStateException(operation + " did not affect exactly one row"));
    }

    private static void requireIdentity(UUID aggregateId, UUID aggregateProjectId,
                                         UUID projectId, UUID expectedAggregateId) {
        if (!aggregateId.equals(expectedAggregateId) || !aggregateProjectId.equals(projectId)) {
            throw new IllegalArgumentException("Contract identity does not match update scope");
        }
    }

    private static void requireTenant(String tenantId) {
        if (tenantId == null || tenantId.isBlank()) throw new IllegalArgumentException("Tenant id is required");
    }

    public record Versioned<T>(T aggregate, long revision) {
        public Versioned {
            Objects.requireNonNull(aggregate, "aggregate");
            if (revision < 0) throw new IllegalArgumentException("Aggregate revision cannot be negative");
        }
    }
}
