package tech.kayys.numou.construction.adapter.postgres.idempotency;

import io.vertx.mutiny.sqlclient.SqlConnection;
import org.junit.jupiter.api.Test;
import tech.kayys.numou.construction.spi.idempotency.TransactionalCommandContext;

import java.lang.reflect.Proxy;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PgTransactionalCommandContextVariationAggregateTest {

    @Test
    void aggregateOperationsFailClosedWhenOptionalFactoryWasNotConfigured() {
        SqlConnection unusedConnection = (SqlConnection) Proxy.newProxyInstance(
                SqlConnection.class.getClassLoader(),
                new Class<?>[]{SqlConnection.class},
                (proxy, method, args) -> {
                    throw new AssertionError("No SQL operation should be invoked by this test");
                });

        TransactionalCommandContext.BoqRevisionOperations unusedBoqOperations =
                new TransactionalCommandContext.BoqRevisionOperations() {
                    @Override
                    public io.smallrye.mutiny.Uni<tech.kayys.numou.construction.domain.boq.BoqRevisionSnapshot>
                    captureDraft(String tenantId, java.util.UUID boqId, java.util.UUID actorId,
                                 tech.kayys.numou.construction.domain.boq.BoqCalculationPolicy policy,
                                 java.time.Instant now) {
                        throw new AssertionError("Not used");
                    }

                    @Override
                    public io.smallrye.mutiny.Uni<tech.kayys.numou.construction.domain.boq.BoqRevisionSnapshot>
                    submitForReview(String tenantId, java.util.UUID boqId, int revisionNumber,
                                    java.util.UUID actorId, java.time.Instant now) {
                        throw new AssertionError("Not used");
                    }

                    @Override
                    public io.smallrye.mutiny.Uni<tech.kayys.numou.construction.domain.boq.BoqRevisionSnapshot>
                    approve(String tenantId, java.util.UUID boqId, int revisionNumber,
                            java.util.UUID actorId, java.time.Instant now) {
                        throw new AssertionError("Not used");
                    }
                };

        PgTransactionalCommandContext context =
                new PgTransactionalCommandContext(unusedConnection, unusedBoqOperations);

        UnsupportedOperationException error = assertThrows(
                UnsupportedOperationException.class, context::variationAggregates);
        assertTrue(error.getMessage().contains("not implemented"));

        UnsupportedOperationException changeOrderError = assertThrows(
                UnsupportedOperationException.class, context::changeOrders);
        assertTrue(changeOrderError.getMessage().contains("not implemented"));
    }

    @Test
    void versionedAggregateRejectsNegativeRevision() {
        assertThrows(IllegalArgumentException.class,
                () -> new TransactionalCommandContext.Versioned<>("aggregate", -1));
    }
}
