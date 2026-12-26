package tech.kayys.numou.construction.spi.variation;

import io.smallrye.mutiny.Uni;
import tech.kayys.numou.construction.domain.variation.ChangeOrder;

import java.util.UUID;

/**
 * Tenant-scoped asynchronous ChangeOrder access for variation commands.
 * Implementations must use the supplied command transaction and fail closed
 * when the aggregate is missing or authorization cannot be established.
 */
public interface ChangeOrderCommandAccess {
    Uni<ChangeOrder> findForUpdate(String tenantId, UUID changeOrderId);

    Uni<Void> requireCanRevise(String tenantId, UUID changeOrderId, UUID actorId);

    Uni<Void> requireCanReview(String tenantId, UUID changeOrderId, UUID actorId);
}
