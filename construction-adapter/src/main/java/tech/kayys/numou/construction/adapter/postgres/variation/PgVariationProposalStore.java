package tech.kayys.numou.construction.adapter.postgres.variation;

import io.smallrye.mutiny.Uni;
import io.vertx.mutiny.sqlclient.Row;
import io.vertx.mutiny.sqlclient.RowSet;
import io.vertx.mutiny.sqlclient.SqlConnection;
import io.vertx.mutiny.sqlclient.Tuple;
import io.vertx.core.json.JsonObject;
import tech.kayys.numou.construction.spi.outbox.TransactionalOutboxEvent;
import tech.kayys.numou.construction.domain.variation.VariationLineApproval;
import tech.kayys.numou.construction.domain.variation.VariationProposalLine;
import tech.kayys.numou.construction.domain.variation.VariationProposalRevision;
import tech.kayys.numou.construction.spi.variation.VariationProposalStore;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Currency;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Transaction-bound PostgreSQL implementation. The supplied connection must be
 * owned by the caller's command transaction; this adapter never acquires a pool
 * connection or commits/rolls back.
 */
public final class PgVariationProposalStore implements VariationProposalStore {
    private static final String FIND_CURRENT = """
            SELECT r.revision_id, r.change_order_id, r.revision_number, r.supersedes_revision_id, r.created_at
              FROM construction_variation_proposal_head h
              JOIN construction_variation_proposal_revision r
                ON r.tenant_id = h.tenant_id AND r.change_order_id = h.change_order_id
               AND r.revision_id = h.current_revision_id
             WHERE h.tenant_id = $1 AND h.change_order_id = $2
            """;
    private static final String LIST_REVISIONS = """
            SELECT revision_id, change_order_id, revision_number, supersedes_revision_id, created_at
              FROM construction_variation_proposal_revision
             WHERE tenant_id = $1 AND change_order_id = $2
             ORDER BY revision_number
            """;
    private static final String LOAD_LINES = """
            SELECT line_id, source_change_order_item_id, proposed_amount, currency_code, description
              FROM construction_variation_proposal_line
             WHERE tenant_id = $1 AND change_order_id = $2 AND revision_id = $3
             ORDER BY line_id
            """;
    private static final String FIND_REVISION_KEY = """
            SELECT revision_id, request_fingerprint
              FROM construction_variation_proposal_revision
             WHERE tenant_id = $1 AND idempotency_key = $2
            """;
    private static final String FIND_REVISION_BY_KEY = """
            SELECT revision_id, change_order_id, revision_number, supersedes_revision_id, created_at
              FROM construction_variation_proposal_revision
             WHERE tenant_id = $1 AND idempotency_key = $2
            """;
    private static final String FIND_DECISION_KEY = """
            SELECT revision_id, line_id, reviewer_id, request_fingerprint
              FROM construction_variation_line_decision
             WHERE tenant_id = $1 AND idempotency_key = $2
            """;
    private static final String ENSURE_HEAD = """
            INSERT INTO construction_variation_proposal_head
                (tenant_id, change_order_id, current_revision_id, current_revision_number)
            VALUES ($1, $2, NULL, 0)
            ON CONFLICT (tenant_id, change_order_id) DO NOTHING
            """;
    private static final String LOCK_HEAD = """
            SELECT current_revision_id, current_revision_number
              FROM construction_variation_proposal_head
             WHERE tenant_id = $1 AND change_order_id = $2
             FOR UPDATE
            """;
    private static final String INSERT_REVISION = """
            INSERT INTO construction_variation_proposal_revision
                (tenant_id, change_order_id, revision_id, revision_number, supersedes_revision_id,
                 created_at, currency_code, line_count, idempotency_key, request_fingerprint)
            VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10)
            """;
    private static final String INSERT_LINE = """
            INSERT INTO construction_variation_proposal_line
                (tenant_id, change_order_id, revision_id, line_id, source_change_order_item_id,
                 proposed_amount, currency_code, description)
            VALUES ($1, $2, $3, $4, $5, $6, $7, $8)
            """;
    private static final String UPDATE_HEAD = """
            UPDATE construction_variation_proposal_head
               SET current_revision_id = $3, current_revision_number = $4, updated_at = now()
             WHERE tenant_id = $1 AND change_order_id = $2
               AND current_revision_id IS NOT DISTINCT FROM $5
               AND current_revision_number = $6
            """;
    private static final String FIND_DECISION_LINE = """
            SELECT l.proposed_amount, l.currency_code
              FROM construction_variation_proposal_head h
              JOIN construction_variation_proposal_line l
                ON l.tenant_id = h.tenant_id AND l.change_order_id = h.change_order_id
               AND l.revision_id = h.current_revision_id
             WHERE h.tenant_id = $1 AND h.change_order_id = $2
               AND h.current_revision_id = $3 AND l.line_id = $4
             FOR UPDATE OF h
            """;
    private static final String INSERT_DECISION = """
            INSERT INTO construction_variation_line_decision
                (tenant_id, change_order_id, revision_id, line_id, reviewer_id, outcome,
                 approved_amount, currency_code, reason, idempotency_key, request_fingerprint, decided_at)
            VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11, now())
            ON CONFLICT DO NOTHING
            """;

    private final SqlConnection connection;

    public PgVariationProposalStore(SqlConnection connection) {
        this.connection = Objects.requireNonNull(connection, "connection");
    }

    @Override
    public Uni<Optional<VariationProposalRevision>> findCurrent(String tenantId, UUID changeOrderId) {
        requireTenant(tenantId);
        Objects.requireNonNull(changeOrderId, "changeOrderId");
        return connection.preparedQuery(FIND_CURRENT).execute(Tuple.of(tenantId, changeOrderId))
                .flatMap(rows -> rows.iterator().hasNext()
                        ? loadRevision(tenantId, rows.iterator().next()).map(Optional::of)
                        : Uni.createFrom().item(Optional.empty()));
    }

    @Override
    public Uni<Optional<VariationProposalRevision>> findRevisionByIdempotencyKey(
            String tenantId, String idempotencyKey) {
        requireTenant(tenantId);
        requireText(idempotencyKey, "idempotencyKey");
        return connection.preparedQuery(FIND_REVISION_BY_KEY)
                .execute(Tuple.of(tenantId, idempotencyKey))
                .flatMap(rows -> rows.iterator().hasNext()
                        ? loadRevision(tenantId, rows.iterator().next()).map(Optional::of)
                        : Uni.createFrom().item(Optional.empty()));
    }

    @Override
    public Uni<List<VariationProposalRevision>> listRevisions(String tenantId, UUID changeOrderId) {
        requireTenant(tenantId);
        Objects.requireNonNull(changeOrderId, "changeOrderId");
        return connection.preparedQuery(LIST_REVISIONS).execute(Tuple.of(tenantId, changeOrderId))
                .flatMap(rows -> {
                    List<Row> headers = new ArrayList<>();
                    rows.forEach(headers::add);
                    Uni<List<VariationProposalRevision>> result = Uni.createFrom().item(new ArrayList<>());
                    for (Row header : headers) {
                        result = result.flatMap(found -> loadRevision(tenantId, header)
                                .map(revision -> { found.add(revision); return found; }));
                    }
                    return result.map(List::copyOf);
                });
    }

    @Override
    public Uni<Boolean> appendRevision(String tenantId, VariationProposalRevision revision,
                                       UUID expectedCurrentRevisionId, String idempotencyKey) {
        requireTenant(tenantId);
        Objects.requireNonNull(revision, "revision");
        requireText(idempotencyKey, "idempotencyKey");
        if (idempotencyKey.length() > 255) throw new IllegalArgumentException("idempotencyKey exceeds 255 characters");
        String fingerprint = fingerprint(revision);
        return connection.preparedQuery(FIND_REVISION_KEY).execute(Tuple.of(tenantId, idempotencyKey))
                .flatMap(existing -> {
                    if (existing.iterator().hasNext()) {
                        Row row = existing.iterator().next();
                        return Uni.createFrom().item(fingerprint.equals(row.getString("request_fingerprint")));
                    }
                    return connection.preparedQuery(ENSURE_HEAD).execute(Tuple.of(tenantId, revision.changeOrderId()))
                            .flatMap(ignored -> connection.preparedQuery(LOCK_HEAD)
                                    .execute(Tuple.of(tenantId, revision.changeOrderId())))
                            .flatMap(headRows -> {
                                if (!headRows.iterator().hasNext()) return Uni.createFrom().failure(
                                        new IllegalStateException("Proposal head disappeared while locked"));
                                Row head = headRows.iterator().next();
                                UUID currentId = head.getUUID("current_revision_id");
                                int currentNumber = head.getInteger("current_revision_number");
                                return connection.preparedQuery(FIND_REVISION_KEY).execute(Tuple.of(tenantId, idempotencyKey))
                                        .flatMap(retry -> {
                                            if (retry.iterator().hasNext()) {
                                                Row row = retry.iterator().next();
                                                return Uni.createFrom().item(fingerprint.equals(row.getString("request_fingerprint")));
                                            }
                                            if (!Objects.equals(currentId, expectedCurrentRevisionId)
                                                    || revision.revisionNumber() != currentNumber + 1
                                                    || !Objects.equals(revision.supersedesRevisionId(), currentId)) {
                                                return Uni.createFrom().item(false);
                                            }
                                            if (currentNumber == 0 && revision.supersedesRevisionId() != null) {
                                                return Uni.createFrom().item(false);
                                            }
                                            String currency = revision.lines().get(0).currency().getCurrencyCode();
                                            return connection.preparedQuery(INSERT_REVISION).execute(Tuple.of(
                                                            tenantId, revision.changeOrderId(), revision.revisionId(),
                                                            revision.revisionNumber(), revision.supersedesRevisionId(),
                                                            toOffsetDateTime(revision.createdAt()), currency,
                                                            revision.lines().size(), idempotencyKey, fingerprint))
                                                    .flatMap(inserted -> insertLines(tenantId, revision)
                                                            .flatMap(v -> connection.preparedQuery(UPDATE_HEAD).execute(Tuple.of(
                                                                    tenantId, revision.changeOrderId(), revision.revisionId(),
                                                                    revision.revisionNumber(), currentId, currentNumber)))
                                                            .flatMap(updated -> updated.rowCount() == 1
                                                                    ? appendOutbox(tenantId, revision.changeOrderId(),
                                                                            "VariationProposalRevisionAppended",
                                                                            new JsonObject().put("revisionId", revision.revisionId().toString())
                                                                                    .put("revisionNumber", revision.revisionNumber())
                                                                                    .put("supersedesRevisionId", revision.supersedesRevisionId() == null
                                                                                            ? null : revision.supersedesRevisionId().toString())
                                                                                    .put("lineCount", revision.lines().size()).encode(),
                                                                            revision.createdAt()).replaceWith(true)
                                                                    : Uni.createFrom().failure(new IllegalStateException(
                                                                            "Proposal head compare-and-set failed after revision insert"))));
                                        });
                            });
                });
    }

    @Override
    public Uni<Boolean> recordDecision(String tenantId, UUID changeOrderId, VariationLineApproval decision,
                                       UUID reviewerId, String idempotencyKey) {
        requireTenant(tenantId);
        Objects.requireNonNull(changeOrderId, "changeOrderId");
        Objects.requireNonNull(decision, "decision");
        Objects.requireNonNull(reviewerId, "reviewerId");
        requireText(idempotencyKey, "idempotencyKey");
        if (idempotencyKey.length() > 255) throw new IllegalArgumentException("idempotencyKey exceeds 255 characters");
        String fingerprint = fingerprint(changeOrderId, decision, reviewerId);
        return connection.preparedQuery(FIND_DECISION_KEY).execute(Tuple.of(tenantId, idempotencyKey))
                .flatMap(existing -> {
                    if (existing.iterator().hasNext()) {
                        Row row = existing.iterator().next();
                        return Uni.createFrom().item(decision.revisionId().equals(row.getUUID("revision_id"))
                                && decision.lineId().equals(row.getUUID("line_id"))
                                && reviewerId.equals(row.getUUID("reviewer_id"))
                                && fingerprint.equals(row.getString("request_fingerprint")));
                    }
                    return connection.preparedQuery(FIND_DECISION_LINE)
                            .execute(Tuple.of(tenantId, changeOrderId, decision.revisionId(), decision.lineId()))
                            .flatMap(lines -> {
                                if (!lines.iterator().hasNext()) return Uni.createFrom().item(false);
                                Row line = lines.iterator().next();
                                BigDecimal proposed = line.getBigDecimal("proposed_amount");
                                String currency = line.getString("currency_code").trim();
                                boolean invalidOutcome = switch (decision.outcome()) {
                                    case APPROVED -> decision.approvedAmount().compareTo(proposed) != 0;
                                    case PARTIALLY_APPROVED -> decision.approvedAmount().signum() <= 0
                                            || decision.approvedAmount().compareTo(proposed) >= 0;
                                    case REJECTED -> decision.approvedAmount().signum() != 0;
                                };
                                if (invalidOutcome || decision.approvedAmount().compareTo(proposed) > 0
                                        || !currency.equals(decision.currency().getCurrencyCode())) {
                                    return Uni.createFrom().item(false);
                                }
                                return connection.preparedQuery(FIND_DECISION_KEY).execute(Tuple.of(tenantId, idempotencyKey))
                                        .flatMap(retry -> {
                                            if (retry.iterator().hasNext()) {
                                                Row row = retry.iterator().next();
                                                return Uni.createFrom().item(decision.revisionId().equals(row.getUUID("revision_id"))
                                                        && decision.lineId().equals(row.getUUID("line_id"))
                                                        && reviewerId.equals(row.getUUID("reviewer_id"))
                                                        && fingerprint.equals(row.getString("request_fingerprint")));
                                            }
                                            return connection.preparedQuery(INSERT_DECISION).execute(Tuple.of(
                                                            tenantId, changeOrderId, decision.revisionId(), decision.lineId(),
                                                            reviewerId, decision.outcome().name(), decision.approvedAmount(),
                                                            currency, decision.reason(), idempotencyKey, fingerprint))
                                                    .flatMap(inserted -> inserted.rowCount() == 1
                                                            ? appendOutbox(tenantId, changeOrderId, "VariationLineDecisionRecorded",
                                                                    new JsonObject().put("revisionId", decision.revisionId().toString())
                                                                            .put("lineId", decision.lineId().toString())
                                                                            .put("reviewerId", reviewerId.toString())
                                                                            .put("outcome", decision.outcome().name())
                                                                            .put("approvedAmount", decision.approvedAmount().toPlainString())
                                                                            .put("currency", currency).encode(),
                                                                    java.time.Instant.now()).replaceWith(true)
                                                            : Uni.createFrom().item(false));
                                        });
                            });
                });
    }

    private Uni<Void> appendOutbox(String tenantId, UUID aggregateId, String eventType,
                                   String payloadJson, java.time.Instant occurredAt) {
        TransactionalOutboxEvent event = new TransactionalOutboxEvent(UUID.randomUUID(), tenantId,
                "ConstructionChangeOrder", aggregateId, eventType, payloadJson, occurredAt);
        return connection.preparedQuery("""
                INSERT INTO construction_outbox_event
                    (event_id, tenant_id, aggregate_type, aggregate_id, event_type, payload,
                     occurred_at, status, attempts, available_at)
                VALUES ($1, $2, $3, $4, $5, $6::jsonb, $7, 'PENDING', 0, $7)
                """).execute(Tuple.of(event.eventId(), event.tenantId(), event.aggregateType(),
                event.aggregateId(), event.eventType(), event.payloadJson(), toOffsetDateTime(event.occurredAt())))
                .flatMap(rows -> rows.rowCount() == 1 ? Uni.createFrom().voidItem()
                        : Uni.createFrom().failure(new IllegalStateException("Variation outbox insert failed")));
    }

    private Uni<Void> insertLines(String tenantId, VariationProposalRevision revision) {
        Uni<Void> writes = Uni.createFrom().voidItem();
        for (VariationProposalLine line : revision.lines()) {
            writes = writes.flatMap(ignored -> connection.preparedQuery(INSERT_LINE).execute(Tuple.of(
                    tenantId, revision.changeOrderId(), revision.revisionId(), line.lineId(),
                    line.sourceChangeOrderItemId(), line.proposedAmount(), line.currency().getCurrencyCode(),
                    line.description())).replaceWithVoid());
        }
        return writes;
    }

    private Uni<VariationProposalRevision> loadRevision(String tenantId, Row header) {
        UUID changeOrderId = header.getUUID("change_order_id");
        UUID revisionId = header.getUUID("revision_id");
        return connection.preparedQuery(LOAD_LINES).execute(Tuple.of(tenantId, changeOrderId, revisionId))
                .map(rows -> {
                    List<VariationProposalLine> lines = new ArrayList<>();
                    for (Row row : rows) {
                        lines.add(new VariationProposalLine(row.getUUID("line_id"),
                                row.getUUID("source_change_order_item_id"), row.getBigDecimal("proposed_amount"),
                                Currency.getInstance(row.getString("currency_code").trim()),
                                row.getString("description")));
                    }
                    return new VariationProposalRevision(revisionId, changeOrderId,
                            header.getInteger("revision_number"), header.getUUID("supersedes_revision_id"),
                            lines, header.getOffsetDateTime("created_at").toInstant());
                });
    }

    private static String fingerprint(VariationProposalRevision revision) {
        // Exclude generated revision identity and timestamp: retries of the same
        // semantic command must match even when the application reconstructs them.
        StringBuilder value = new StringBuilder()
                .append(revision.changeOrderId()).append('|')
                .append(revision.revisionNumber()).append('|').append(revision.supersedesRevisionId());
        revision.lines().stream().sorted((a, b) -> a.lineId().compareTo(b.lineId())).forEach(line ->
                value.append('|').append(line.lineId()).append(':').append(line.sourceChangeOrderItemId())
                        .append(':').append(line.proposedAmount().stripTrailingZeros().toPlainString())
                        .append(':').append(line.currency().getCurrencyCode()).append(':').append(line.description()));
        return sha256(value.toString());
    }

    private static String fingerprint(UUID changeOrderId, VariationLineApproval decision, UUID reviewerId) {
        return sha256(changeOrderId + "|" + decision.revisionId() + "|" + decision.lineId() + "|"
                + reviewerId + "|" + decision.outcome() + "|" + decision.approvedAmount().stripTrailingZeros().toPlainString()
                + "|" + decision.currency().getCurrencyCode() + "|" + decision.reason());
    }

    private static String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is unavailable", impossible);
        }
    }

    private static OffsetDateTime toOffsetDateTime(java.time.Instant value) {
        return value.atOffset(ZoneOffset.UTC);
    }

    private static void requireTenant(String tenantId) {
        requireText(tenantId, "tenantId");
    }

    private static void requireText(String value, String name) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException(name + " is required");
    }
}
