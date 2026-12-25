package tech.kayys.numou.construction.adapter.postgres.idempotency;

import io.vertx.mutiny.sqlclient.SqlConnection;
import tech.kayys.numou.construction.spi.idempotency.TransactionalCommandContext;

/**
 * Creates variation ledger operations on the command's existing transaction.
 * Implementations must use only the supplied connection; never acquire from PgPool.
 */
public interface PgVariationApplicationOperationsFactory {
    TransactionalCommandContext.VariationApplicationOperations create(SqlConnection connection);
}
