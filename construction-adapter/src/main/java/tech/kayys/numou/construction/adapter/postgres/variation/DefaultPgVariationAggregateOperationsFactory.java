package tech.kayys.numou.construction.adapter.postgres.variation;

import io.vertx.mutiny.sqlclient.SqlConnection;
import tech.kayys.numou.construction.adapter.postgres.idempotency.PgVariationAggregateOperationsFactory;
import tech.kayys.numou.construction.spi.idempotency.TransactionalCommandContext;

import java.util.Objects;

/** Binds canonical variation aggregate operations to the caller-owned transaction. */
public final class DefaultPgVariationAggregateOperationsFactory
        implements PgVariationAggregateOperationsFactory {

    @Override
    public TransactionalCommandContext.VariationAggregateOperations create(SqlConnection connection) {
        PgConstructionVariationAggregateStore store =
                new PgConstructionVariationAggregateStore(Objects.requireNonNull(connection, "connection"));
        return new TransactionalCommandContext.VariationAggregateOperations() {
            @Override
            public io.smallrye.mutiny.Uni<java.util.Optional<TransactionalCommandContext.Versioned<
                    tech.kayys.numou.construction.domain.contract.ConstructionContract>>> loadContractForUpdate(
                    String tenantId, java.util.UUID projectId, java.util.UUID contractId) {
                return store.loadContractForUpdate(tenantId, projectId, contractId)
                        .map(result -> result.map(v -> new TransactionalCommandContext.Versioned<>(
                                v.aggregate(), v.revision())));
            }

            @Override
            public io.smallrye.mutiny.Uni<Void> insertContract(
                    String tenantId, tech.kayys.numou.construction.domain.contract.ConstructionContract contract) {
                return store.insertContract(tenantId, contract);
            }

            @Override
            public io.smallrye.mutiny.Uni<Boolean> updateContractStatus(
                    String tenantId, java.util.UUID projectId, java.util.UUID contractId,
                    long expectedRevision, tech.kayys.numou.construction.domain.contract.ConstructionContract contract) {
                return store.updateContractStatus(tenantId, projectId, contractId, expectedRevision, contract);
            }

            @Override
            public io.smallrye.mutiny.Uni<java.util.Optional<TransactionalCommandContext.Versioned<
                    tech.kayys.numou.construction.domain.variation.ChangeOrder>>> loadChangeOrderForUpdate(
                    String tenantId, java.util.UUID projectId, java.util.UUID contractId, java.util.UUID changeOrderId) {
                return store.loadChangeOrderForUpdate(tenantId, projectId, contractId, changeOrderId)
                        .map(result -> result.map(v -> new TransactionalCommandContext.Versioned<>(
                                v.aggregate(), v.revision())));
            }

            @Override
            public io.smallrye.mutiny.Uni<Void> insertChangeOrder(
                    String tenantId, tech.kayys.numou.construction.domain.variation.ChangeOrder changeOrder) {
                return store.insertChangeOrder(tenantId, changeOrder);
            }

            @Override
            public io.smallrye.mutiny.Uni<Boolean> updateChangeOrderState(
                    String tenantId, java.util.UUID projectId, java.util.UUID contractId,
                    long expectedRevision, tech.kayys.numou.construction.domain.variation.ChangeOrder changeOrder) {
                return store.updateChangeOrderState(tenantId, projectId, contractId, expectedRevision, changeOrder);
            }

            @Override
            public io.smallrye.mutiny.Uni<java.util.List<
                    tech.kayys.numou.construction.domain.variation.ChangeOrderItem>> loadItemsForUpdate(
                    String tenantId, java.util.UUID projectId, java.util.UUID contractId, java.util.UUID changeOrderId) {
                return store.loadItemsForUpdate(tenantId, projectId, contractId, changeOrderId);
            }

            @Override
            public io.smallrye.mutiny.Uni<Void> insertItem(
                    String tenantId, java.util.UUID projectId, java.util.UUID contractId,
                    java.util.UUID changeOrderId,
                    tech.kayys.numou.construction.domain.variation.ChangeOrderItem item) {
                return store.insertItem(tenantId, projectId, contractId, changeOrderId, item);
            }
        };
    }
}
