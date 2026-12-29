package tech.kayys.numou.construction.adapter.postgres.idempotency;

import io.vertx.mutiny.sqlclient.SqlConnection;
import tech.kayys.numou.construction.spi.idempotency.TransactionalCommandContext;

/**
 * Creates canonical variation aggregate operations on the command runner's
 * existing transaction connection. Implementations must not acquire a pool connection.
 */
public interface PgVariationAggregateOperationsFactory {
    TransactionalCommandContext.VariationAggregateOperations create(SqlConnection connection);
}
