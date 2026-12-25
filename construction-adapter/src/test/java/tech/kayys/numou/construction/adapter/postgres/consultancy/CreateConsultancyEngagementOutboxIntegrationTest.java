package tech.kayys.numou.construction.adapter.postgres.consultancy;

import io.quarkus.test.junit.QuarkusTest;
import io.smallrye.mutiny.Uni;
import io.vertx.mutiny.pgclient.PgPool;
import io.vertx.mutiny.sqlclient.Row;
import io.vertx.mutiny.sqlclient.Tuple;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;
import tech.kayys.numou.construction.adapter.postgres.idempotency.PgBoqRevisionOperationsFactory;
import tech.kayys.numou.construction.adapter.postgres.idempotency.PgTransactionalCommandRunner;
import tech.kayys.numou.construction.application.consultancy.ConsultancyAuthorization;
import tech.kayys.numou.construction.application.consultancy.ConsultancyTenantContext;
import tech.kayys.numou.construction.application.consultancy.CreateConsultancyEngagementCommand;
import tech.kayys.numou.construction.application.consultancy.CreateConsultancyEngagementHandler;
import tech.kayys.numou.construction.application.consultancy.ConsultancyEngagementReceipt;
import tech.kayys.numou.construction.application.idempotency.CommandOutcomeCodec;
import tech.kayys.numou.construction.application.idempotency.IdempotentCommandExecutor;
import tech.kayys.numou.construction.domain.boq.BoqCalculationPolicy;
import tech.kayys.numou.construction.domain.boq.BoqRevisionSnapshot;
import tech.kayys.numou.construction.spi.idempotency.TransactionalCommandContext;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** Verifies engagement creation and its outbox event share the idempotent transaction. */
@QuarkusTest
class CreateConsultancyEngagementOutboxIntegrationTest {
    @Inject PgPool pool;

    @Test
    void createAndReplayPersistExactlyOneCreationEvent() {
        PgTransactionalCommandRunner runner = new PgTransactionalCommandRunner(pool, unusedBoqFactory());
        CommandOutcomeCodec codec = new CommandOutcomeCodec() {
            private Object lastEncoded;
            @Override public String encode(Object value) {
                lastEncoded = value;
                return "{}";
            }
            @SuppressWarnings("unchecked")
            @Override public <T> T decode(String json, Class<T> resultType) {
                return (T) lastEncoded;
            }
        };
        IdempotentCommandExecutor idempotency = new IdempotentCommandExecutor(runner, codec);
        CreateConsultancyEngagementHandler handler = new CreateConsultancyEngagementHandler(
                idempotency, request -> Uni.createFrom().voidItem(), Clock.systemUTC());

        String tenantId = "consultancy-created-event-" + UUID.randomUUID();
        UUID actorId = UUID.randomUUID();
        CreateConsultancyEngagementCommand command = new CreateConsultancyEngagementCommand(
                new ConsultancyTenantContext(tenantId, actorId),
                "create-" + UUID.randomUUID(),
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                "ENG-" + UUID.randomUUID(), "Structural consultancy",
                "Design review and construction supervision");

        ConsultancyEngagementReceipt first = handler.handle(command).await().indefinitely();
        ConsultancyEngagementReceipt replay = handler.handle(command).await().indefinitely();

        assertEquals(first.engagementId(), replay.engagementId());
        assertEquals(first.status(), replay.status());
        Row event = pool.preparedQuery("""
                SELECT event_type, payload->>'action' AS action,
                       payload->>'engagementId' AS engagement_id,
                       payload->>'actorId' AS actor_id
                  FROM construction_outbox_event
                 WHERE tenant_id = $1 AND aggregate_id = $2
                """).execute(Tuple.of(tenantId, first.engagementId()))
                .await().indefinitely().iterator().next();

        assertEquals("ConsultancyEngagement.Created", event.getString("event_type"));
        assertEquals("CREATED", event.getString("action"));
        assertEquals(first.engagementId().toString(), event.getString("engagement_id"));
        assertEquals(actorId.toString(), event.getString("actor_id"));

        Row count = pool.preparedQuery("""
                SELECT count(*) AS event_count
                  FROM construction_outbox_event
                 WHERE tenant_id = $1 AND aggregate_id = $2
                   AND event_type = 'ConsultancyEngagement.Created'
                """).execute(Tuple.of(tenantId, first.engagementId()))
                .await().indefinitely().iterator().next();
        assertEquals(1L, count.getLong("event_count"));
    }

    private static PgBoqRevisionOperationsFactory unusedBoqFactory() {
        return connection -> new TransactionalCommandContext.BoqRevisionOperations() {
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
        };
    }
}
