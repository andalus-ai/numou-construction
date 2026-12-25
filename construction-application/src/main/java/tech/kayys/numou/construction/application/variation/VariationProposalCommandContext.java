package tech.kayys.numou.construction.application.variation;

import java.util.Objects;
import java.util.UUID;

/**
 * Trusted command identity derived from authenticated runtime scope.
 * Aggregate access is deliberately supplied by TransactionalCommandContext so
 * it cannot silently open a second connection outside the command transaction.
 */
public interface VariationProposalCommandContext {
    String tenantId();
    UUID actorId();

    default void validate() {
        if (tenantId() == null || tenantId().isBlank()) {
            throw new IllegalStateException("Trusted tenant context is required");
        }
        Objects.requireNonNull(actorId(), "Trusted actor context is required");
    }
}
