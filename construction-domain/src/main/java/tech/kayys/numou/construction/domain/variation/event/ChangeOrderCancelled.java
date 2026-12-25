package tech.kayys.numou.construction.domain.variation.event;

import tech.kayys.numou.foundation.domain.event.DomainEvent;
import java.time.Instant;
import java.util.UUID;

public record ChangeOrderCancelled(UUID eventId, Instant occurredAt, UUID changeOrderId, UUID projectId, String reason)
        implements DomainEvent {
    @Override public String eventType() { return "construction.change-order-cancelled"; }
}
