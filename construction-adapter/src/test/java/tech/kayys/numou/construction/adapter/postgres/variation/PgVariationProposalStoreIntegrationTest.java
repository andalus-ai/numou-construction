package tech.kayys.numou.construction.adapter.postgres.variation;

import io.quarkus.test.junit.QuarkusTest;
import io.smallrye.mutiny.Uni;
import io.vertx.mutiny.pgclient.PgPool;
import io.vertx.mutiny.sqlclient.Tuple;
import jakarta.inject.Inject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tech.kayys.numou.construction.adapter.postgres.idempotency.PgTransactionalCommandRunner;
import tech.kayys.numou.construction.domain.boq.BoqCalculationPolicy;
import tech.kayys.numou.construction.domain.boq.BoqRevisionSnapshot;
import tech.kayys.numou.construction.domain.variation.VariationLineApproval;
import tech.kayys.numou.construction.domain.variation.VariationProposalLine;
import tech.kayys.numou.construction.domain.variation.VariationProposalRevision;
import tech.kayys.numou.construction.spi.idempotency.TransactionalCommandContext;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.Currency;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

@QuarkusTest
class PgVariationProposalStoreIntegrationTest {
    @Inject PgPool pool;
    private PgTransactionalCommandRunner runner;

    @BeforeEach
    void createRunner() {
        runner = new PgTransactionalCommandRunner(pool, connection -> new TransactionalCommandContext.BoqRevisionOperations() {
            @Override public Uni<BoqRevisionSnapshot> captureDraft(String tenantId, UUID boqId, UUID actorId,
                    BoqCalculationPolicy policy, Instant now) {
                return Uni.createFrom().failure(new UnsupportedOperationException("not used"));
            }
            @Override public Uni<BoqRevisionSnapshot> submitForReview(String tenantId, UUID boqId, int revisionNumber,
                    UUID actorId, Instant now) {
                return Uni.createFrom().failure(new UnsupportedOperationException("not used"));
            }
            @Override public Uni<BoqRevisionSnapshot> approve(String tenantId, UUID boqId, int revisionNumber,
                    UUID actorId, Instant now) {
                return Uni.createFrom().failure(new UnsupportedOperationException("not used"));
            }
        });
    }

    @Test
    void appendRoundTripsWithTenantIsolationAndIdempotentRetry() {
        String tenant = "variation-it-" + UUID.randomUUID();
        UUID changeOrderId = UUID.randomUUID();
        // Same key and same payload returns success without a duplicate revision or event.
        String key = "variation-replay-" + UUID.randomUUID();
        VariationProposalRevision replayable = revision(changeOrderId, 1, null, "900.00");
        assertTrue(runner.inTransaction(context -> context.variationProposals()
                .appendRevision(tenant, replayable, null, key)).await().indefinitely());
        assertTrue(runner.inTransaction(context -> context.variationProposals()
                .appendRevision(tenant, replayable, null, key)).await().indefinitely());

        var current = runner.inTransaction(context -> context.variationProposals()
                .findCurrent(tenant, changeOrderId)).await().indefinitely();
        assertTrue(current.isPresent());
        assertEquals(replayable.revisionId(), current.orElseThrow().revisionId());
        assertTrue(runner.inTransaction(context -> context.variationProposals()
                .findCurrent(tenant + "-other", changeOrderId)).await().indefinitely().isEmpty());
        assertEquals(1L, count("SELECT count(*) FROM construction_variation_proposal_revision WHERE tenant_id=$1 AND change_order_id=$2 AND idempotency_key=$3",
                tenant, changeOrderId, key));
    }

 
    @Test
    void semanticRetryWithReconstructedRevisionReturnsOriginalPersistedRevision() {
        String tenant = "variation-semantic-replay-" + UUID.randomUUID();
        UUID changeOrderId = UUID.randomUUID();
        UUID lineId = UUID.randomUUID();
        UUID sourceItemId = UUID.randomUUID();
        String key = "semantic-replay-" + UUID.randomUUID();
        VariationProposalLine line = new VariationProposalLine(lineId, sourceItemId,
                new BigDecimal("125.00"), Currency.getInstance("IDR"), "Additional work");
        VariationProposalRevision firstAttempt = new VariationProposalRevision(
                UUID.randomUUID(), changeOrderId, 1, null, List.of(line), Instant.now());
        assertTrue(runner.inTransaction(context -> context.variationProposals()
                .appendRevision(tenant, firstAttempt, null, key)).await().indefinitely());

        VariationProposalRevision retryAttempt = new VariationProposalRevision(
                UUID.randomUUID(), changeOrderId, 1, null, List.of(line), Instant.now().plusSeconds(30));
        assertTrue(runner.inTransaction(context -> context.variationProposals()
                .appendRevision(tenant, retryAttempt, null, key)).await().indefinitely());

        var replay = runner.inTransaction(context -> context.variationProposals()
                .findRevisionByIdempotencyKey(tenant, key)).await().indefinitely();
        assertTrue(replay.isPresent());
        assertEquals(firstAttempt.revisionId(), replay.orElseThrow().revisionId());
        assertEquals(1L, count("SELECT count(*) FROM construction_variation_proposal_revision WHERE tenant_id=$1 AND idempotency_key=$2",
                tenant, key));
        assertEquals(1L, count("SELECT count(*) FROM construction_outbox_event WHERE tenant_id=$1 AND aggregate_id=$2 AND event_type='VariationProposalRevisionAppended'",
                tenant, changeOrderId));
    }

    @Test
    void revisionCompareAndSetAllowsOnlyExpectedSuccessor() {
        String tenant = "variation-cas-" + UUID.randomUUID();
        UUID changeOrderId = UUID.randomUUID();
        VariationProposalRevision first = revision(changeOrderId, 1, null, "100.00");
        assertTrue(runner.inTransaction(context -> context.variationProposals()
                .appendRevision(tenant, first, null, "first-" + UUID.randomUUID())).await().indefinitely());

        VariationProposalRevision stale = revision(changeOrderId, 2, UUID.randomUUID(), "110.00");
        assertFalse(runner.inTransaction(context -> context.variationProposals()
                .appendRevision(tenant, stale, first.revisionId(), "stale-" + UUID.randomUUID())).await().indefinitely());

        VariationProposalRevision next = revision(changeOrderId, 2, first.revisionId(), "110.00");
        assertTrue(runner.inTransaction(context -> context.variationProposals()
                .appendRevision(tenant, next, first.revisionId(), "next-" + UUID.randomUUID())).await().indefinitely());
        assertEquals(2, runner.inTransaction(context -> context.variationProposals()
                .findCurrent(tenant, changeOrderId).map(value -> value.orElseThrow().revisionNumber()))
                .await().indefinitely());
    }

    @Test
    void concurrentInitialRevisionAppendsHaveExactlyOneWinner() throws Exception {
        String tenant = "variation-concurrent-" + UUID.randomUUID();
        UUID changeOrderId = UUID.randomUUID();
        VariationProposalRevision first = revision(changeOrderId, 1, null, "100.00");
        VariationProposalRevision second = revision(changeOrderId, 1, null, "200.00");
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<Boolean> a = executor.submit(() -> appendAfterBarrier(tenant, first, ready, start));
            Future<Boolean> b = executor.submit(() -> appendAfterBarrier(tenant, second, ready, start));
            assertTrue(ready.await(10, TimeUnit.SECONDS));
            start.countDown();
            assertNotEquals(a.get(20, TimeUnit.SECONDS), b.get(20, TimeUnit.SECONDS));
        } finally {
            start.countDown();
            executor.shutdownNow();
        }
        assertEquals(1L, count("SELECT count(*) FROM construction_variation_proposal_revision WHERE tenant_id=$1 AND change_order_id=$2",
                tenant, changeOrderId));
        assertEquals(1L, count("SELECT count(*) FROM construction_outbox_event WHERE tenant_id=$1 AND aggregate_id=$2 AND event_type='VariationProposalRevisionAppended'",
                tenant, changeOrderId));
    }

    private boolean appendAfterBarrier(String tenant, VariationProposalRevision revision,
                                       CountDownLatch ready, CountDownLatch start) throws InterruptedException {
        ready.countDown();
        if (!start.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("Timed out waiting for concurrent start");
        return runner.inTransaction(context -> context.variationProposals()
                .appendRevision(tenant, revision, null, "concurrent-" + revision.revisionId()))
                .await().indefinitely();
    }

    @Test
    void decisionsAreCurrentRevisionScopedAndWriteOutboxAtomically() {
        String tenant = "variation-decision-" + UUID.randomUUID();
        UUID changeOrderId = UUID.randomUUID();
        UUID reviewer = UUID.randomUUID();
        VariationProposalRevision revision = revision(changeOrderId, 1, null, "100.00");
        assertTrue(runner.inTransaction(context -> context.variationProposals()
                .appendRevision(tenant, revision, null, "append-" + UUID.randomUUID())).await().indefinitely());
        VariationProposalLine line = revision.lines().get(0);
        VariationLineApproval decision = new VariationLineApproval(revision.revisionId(), line.lineId(),
                VariationLineApproval.Outcome.PARTIALLY_APPROVED, new BigDecimal("60.00"),
                Currency.getInstance("IDR"), "Reduce scope");

        String decisionKey = "decision-" + UUID.randomUUID();
        assertTrue(runner.inTransaction(context -> context.variationProposals()
                .recordDecision(tenant, changeOrderId, decision, reviewer, decisionKey)).await().indefinitely());
        assertTrue(runner.inTransaction(context -> context.variationProposals()
                .recordDecision(tenant, changeOrderId, decision, reviewer, decisionKey)).await().indefinitely());

        assertEquals(1L, count("SELECT count(*) FROM construction_variation_line_decision WHERE tenant_id=$1 AND idempotency_key=$2",
                tenant, decisionKey));
        assertEquals(1L, count("SELECT count(*) FROM construction_outbox_event WHERE tenant_id=$1 AND aggregate_id=$2 AND event_type='VariationLineDecisionRecorded'",
                tenant, changeOrderId));
    }

    @Test
    void commandFailureRollsBackRevisionLinesAndOutbox() {
        String tenant = "variation-rollback-" + UUID.randomUUID();
        UUID changeOrderId = UUID.randomUUID();
        VariationProposalRevision revision = revision(changeOrderId, 1, null, "75.00");
        assertThrows(RuntimeException.class, () -> runner.inTransaction(context ->
                context.variationProposals().appendRevision(tenant, revision, null, "rollback-" + UUID.randomUUID())
                        .flatMap(saved -> Uni.createFrom().failure(new IllegalStateException("injected rollback"))))
                .await().indefinitely());

        assertEquals(0L, count("SELECT count(*) FROM construction_variation_proposal_revision WHERE tenant_id=$1 AND change_order_id=$2",
                tenant, changeOrderId));
        assertEquals(0L, count("SELECT count(*) FROM construction_variation_proposal_line WHERE tenant_id=$1 AND change_order_id=$2",
                tenant, changeOrderId));
        assertEquals(0L, count("SELECT count(*) FROM construction_outbox_event WHERE tenant_id=$1 AND aggregate_id=$2 AND event_type='VariationProposalRevisionAppended'",
                tenant, changeOrderId));
    }

    private VariationProposalRevision revision(UUID changeOrderId, int number, UUID supersedes, String amount) {
        VariationProposalLine line = new VariationProposalLine(UUID.randomUUID(), UUID.randomUUID(),
                new BigDecimal(amount), Currency.getInstance("IDR"), "Additional construction work");
        return new VariationProposalRevision(UUID.randomUUID(), changeOrderId, number, supersedes,
                List.of(line), Instant.now());
    }

    private long count(String sql, Object... params) {
        return pool.preparedQuery(sql).execute(Tuple.from(java.util.Arrays.asList(params)))
                .await().indefinitely().iterator().next().getLong("count");
    }
}
