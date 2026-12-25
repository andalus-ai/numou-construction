package tech.kayys.numou.construction.adapter.postgres.idempotency;

import io.vertx.mutiny.sqlclient.SqlConnection;
import tech.kayys.numou.construction.spi.variation.ChangeOrderCommandAccess;

/**
 * Creates ChangeOrder access bound to the command runner's active connection.
 * The host application supplies the persistence-specific implementation because
 * this repository does not currently define a canonical PostgreSQL ChangeOrder table.
 */
@FunctionalInterface
public interface PgChangeOrderCommandAccessFactory {
    ChangeOrderCommandAccess create(SqlConnection connection);
}
