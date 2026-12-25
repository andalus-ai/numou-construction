package tech.kayys.numou.construction.adapter.postgres.variation;

import io.vertx.mutiny.sqlclient.SqlConnection;
import tech.kayys.numou.construction.adapter.postgres.idempotency.PgVariationApplicationOperationsFactory;
import tech.kayys.numou.construction.spi.idempotency.TransactionalCommandContext;

import java.util.Objects;

/** Binds variation ledger primitives to the caller-owned PostgreSQL transaction. */
public final class DefaultPgVariationApplicationOperationsFactory
        implements PgVariationApplicationOperationsFactory {

    @Override
    public TransactionalCommandContext.VariationApplicationOperations create(SqlConnection connection) {
        PgVariationApplicationStore store = new PgVariationApplicationStore(
                Objects.requireNonNull(connection, "connection"));
        return new TransactionalCommandContext.VariationApplicationOperations() {
            @Override
            public io.smallrye.mutiny.Uni<Void> initializeBalance(
                    String tenantId, java.util.UUID projectId, java.util.UUID contractId,
                    tech.kayys.numou.construction.domain.contract.ContractValue originalValue) {
                return store.initializeBalance(tenantId, projectId, contractId, originalValue);
            }

            @Override
            public io.smallrye.mutiny.Uni<Void> appendAppliedValuation(
                    String tenantId, java.util.UUID projectId, java.util.UUID contractId,
                    java.util.UUID actorId, long expectedContractRevision,
                    tech.kayys.numou.construction.domain.variation.ContractVariationValuationSnapshot snapshot) {
                return store.appendAppliedValuation(tenantId, projectId, contractId,
                        actorId, expectedContractRevision, snapshot);
            }
        };
    }
}
