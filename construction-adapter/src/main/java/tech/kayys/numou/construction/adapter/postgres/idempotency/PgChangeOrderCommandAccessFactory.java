package tech.kayys.numou.construction.adapter.postgres.idempotency;

import io.vertx.mutiny.sqlclient.SqlConnection;
import tech.kayys.numou.construction.spi.variation.ChangeOrderCommandAccess;

/**
 * Supplies tenant-scoped ChangeOrder loading and authorization bound to the
 * exact connection owned by PgTransactionalCommandRunner.
 */
@FunctionalInterface
public interface PgChangeOrderCommandAccessFactory {
    ChangeOrderCommandAccess create(SqlConnection connection);
}
