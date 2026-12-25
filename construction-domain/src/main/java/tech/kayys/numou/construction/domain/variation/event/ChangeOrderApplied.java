package tech.kayys.numou.construction.domain.variation.event;

import tech.kayys.numou.foundation.domain.event.DomainEvent;
import java.time.Instant;
import java.util.UUID;

/** Published when an approved construction variation is made effective. */
public record ChangeOrderApplied(
        UUID eventId,
        Instant occurredAt,
        UUID changeOrderId,
        UUID projectId,
        UUID contractId
) implements DomainEvent {
    @Override public String eventType() { return "construction.change-order-applied"; }
}
