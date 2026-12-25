package tech.kayys.numou.construction.application.variation;

import tech.kayys.numou.construction.spi.idempotency.TransactionalCommandContext;

import java.util.Objects;
import java.util.UUID;

/**
 * Trusted command identity and transaction-scoped aggregate access.
 * Implementations must derive tenant and actor from authenticated runtime scope.
 */
public interface VariationProposalCommandContext {
    String tenantId();
    UUID actorId();

    /**
     * Loads the change order for update using the same transaction represented by
     * {@code transaction}. Implementations must enforce tenant scope and must not
     * open an independent connection.
     */
    ChangeOrderAccess changeOrders(TransactionalCommandContext transaction);

    interface ChangeOrderAccess {
        tech.kayys.numou.construction.domain.variation.ChangeOrder findForUpdate(UUID changeOrderId);

        /** Checks the actor's permission for the requested operation; fail closed. */
        void requireCanRevise(UUID changeOrderId, UUID actorId);
        void requireCanReview(UUID changeOrderId, UUID actorId);
    }

    default void validate() {
        if (tenantId() == null || tenantId().isBlank()) throw new IllegalStateException("Trusted tenant context is required");
        Objects.requireNonNull(actorId(), "Trusted actor context is required");
    }
}
