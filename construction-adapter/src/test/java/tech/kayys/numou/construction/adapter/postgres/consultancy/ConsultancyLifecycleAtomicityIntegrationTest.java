package tech.kayys.numou.construction.adapter.postgres.consultancy;

import io.quarkus.test.junit.QuarkusTest;
import io.smallrye.mutiny.Uni;
import io.vertx.mutiny.pgclient.PgPool;
import io.vertx.mutiny.sqlclient.Row;
import io.vertx.mutiny.sqlclient.Tuple;
import jakarta.inject.Inject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tech.kayys.numou.construction.adapter.postgres.idempotency.PgTransactionalCommandRunner;
import tech.kayys.numou.construction.domain.consultancy.ConsultancyDeliverable;
import tech.kayys.numou.construction.domain.consultancy.ConsultancyDeliverableHistoryEntry;
import tech.kayys.numou.construction.domain.consultancy.ConsultancyDeliverableId;
import tech.kayys.numou.construction.domain.consultancy.ConsultancyDeliverableStatus;
import tech.kayys.numou.construction.domain.consultancy.ConsultancyEngagement;
import tech.kayys.numou.construction.domain.consultancy.ConsultancyEngagementId;
import tech.kayys.numou.construction.domain.boq.BoqCalculationPolicy;
import tech.kayys.numou.construction.domain.boq.BoqRevisionSnapshot;
import tech.kayys.numou.construction.spi.idempotency.TransactionalCommandContext;
import tech.kayys.numou.construction.spi.outbox.TransactionalOutboxEvent;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** Verifies consultancy aggregate, history and outbox writes roll back as one unit. */
@QuarkusTest
class ConsultancyLifecycleAtomicityIntegrationTest {
    @Inject PgPool pool;
    private PgTransactionalCommandRunner runner;

    @BeforeEach
    void createRunner() {
        runner = new PgTransactionalCommandRunner(pool, connection ->
                new TransactionalCommandContext.BoqRevisionOperations() {
                    @Override public Uni<BoqRevisionSnapshot> captureDraft(
                            String tenantId, UUID boqId, UUID actorId,
                            BoqCalculationPolicy policy, Instant now) {
                        return Uni.createFrom().failure(new UnsupportedOperationException("not used"));
                    }
                    @Override public Uni<BoqRevisionSnapshot> submitForReview(
                            String tenantId, UUID boqId, int revisionNumber, UUID actorId, Instant now) {
                        return Uni.createFrom().failure(new UnsupportedOperationException("not used"));
                    }
                    @Override public Uni<BoqRevisionSnapshot> approve(
                            String tenantId, UUID boqId, int revisionNumber, UUID actorId, Instant now) {
                        return Uni.createFrom().failure(new UnsupportedOperationException("not used"));
                    }
                }, new DefaultPgConsultancyOperationsFactory());
    }

    @Test
    void failedDeliverableTransitionRollsBackAggregateHistoryAndOutboxTogether() {
        String tenant = "consultancy-atomicity-" + UUID.randomUUID();
        UUID actor = UUID.randomUUID();
        ConsultancyEngagement engagement = ConsultancyEngagement.create(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                "ENG-" + UUID.randomUUID(), "Engineering consultancy", "Design review");
        ConsultancyDeliverable draft = ConsultancyDeliverable.create(
                ConsultancyEngagementId.of(engagement.id().value()),
                engagement.clientOrganizationId(), engagement.consultantOrganizationId(),
                "ATOMIC-01", "Design report", "Initial report");

        runner.inTransaction(context -> context.consultancy().saveEngagement(tenant, engagement)
                .flatMap(ignored -> context.consultancy().saveDeliverable(tenant, draft)))
                .await().indefinitely();

        UUID historyId = UUID.randomUUID();
        UUID eventId = UUID.randomUUID();
        assertThrows(IllegalStateException.class, () -> runner.inTransaction(context ->
                context.consultancy().findDeliverable(tenant, draft.id()).flatMap(found -> {
                    ConsultancyDeliverable changed = found.orElseThrow();
                    changed.submit();
                    return context.consultancy().updateDeliverable(tenant, changed)
                            .flatMap(saved -> context.consultancy().appendDeliverableHistory(tenant,
                                    new ConsultancyDeliverableHistoryEntry(
                                            historyId, saved.id().value(), saved.engagementId().value(),
                                            saved.revision(), saved.status(),
                                            ConsultancyDeliverableHistoryEntry.Action.SUBMITTED,
                                            saved.title(), saved.description(), null, null, actor, Instant.now())))
                            .flatMap(ignored -> context.appendOutboxEvent(new TransactionalOutboxEvent(
                                    eventId, tenant, "ConsultancyDeliverable", draft.id().value(),
                                    "ConsultancyDeliverable.Submitted", "{}", Instant.now())))
                            .flatMap(ignored -> Uni.createFrom().failure(
                                    new IllegalStateException("injected failure after all three writes")));
                })).await().indefinitely());

        ConsultancyDeliverable persisted = runner.inTransaction(context ->
                context.consultancy().findDeliverable(tenant, ConsultancyDeliverableId.of(draft.id().value()))
                        .map(found -> found.orElseThrow())).await().indefinitely();
        assertEquals(ConsultancyDeliverableStatus.DRAFT, persisted.status());

        Row history = pool.preparedQuery("""
                SELECT count(*) AS n
                  FROM construction_consultancy_deliverable_history
                 WHERE tenant_id = $1 AND history_id = $2
                """).execute(Tuple.of(tenant, historyId)).await().indefinitely().iterator().next();
        Row outbox = pool.preparedQuery("""
                SELECT count(*) AS n
                  FROM construction_outbox_event
                 WHERE tenant_id = $1 AND event_id = $2
                """).execute(Tuple.of(tenant, eventId)).await().indefinitely().iterator().next();

        assertEquals(0L, history.getLong("n"), "history must roll back with the aggregate");
        assertEquals(0L, outbox.getLong("n"), "outbox event must roll back with the aggregate");
    }
}
