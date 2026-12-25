package tech.kayys.numou.construction.spi.variation;

import tech.kayys.numou.construction.domain.variation.ChangeOrder;

import java.util.UUID;

/**
 * Transaction-bound ChangeOrder loading and authorization for variation commands.
 * Implementations must load the aggregate for update using the transaction context
 * that exposes this port, enforce tenant scope, and fail closed on authorization.
 */
public interface ChangeOrderCommandAccess {
    ChangeOrder findForUpdate(String tenantId, UUID changeOrderId);

    void requireCanRevise(String tenantId, UUID changeOrderId, UUID actorId);

    void requireCanReview(String tenantId, UUID changeOrderId, UUID actorId);
}
