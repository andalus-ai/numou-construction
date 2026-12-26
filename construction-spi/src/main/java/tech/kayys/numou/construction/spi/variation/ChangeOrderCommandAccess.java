package tech.kayys.numou.construction.spi.variation;

import tech.kayys.numou.construction.domain.variation.ChangeOrder;

import java.util.UUID;

/**
 * Tenant-scoped ChangeOrder access for variation commands.
 * Implementations must use the supplied command transaction and fail closed
 * when the aggregate is missing or authorization cannot be established.
 */
public interface ChangeOrderCommandAccess {
    ChangeOrder findForUpdate(String tenantId, UUID changeOrderId);

    void requireCanRevise(String tenantId, UUID changeOrderId, UUID actorId);

    void requireCanReview(String tenantId, UUID changeOrderId, UUID actorId);
}
