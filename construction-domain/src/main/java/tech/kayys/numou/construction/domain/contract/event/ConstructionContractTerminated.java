package tech.kayys.numou.construction.domain.contract.event;

import tech.kayys.numou.foundation.domain.event.DomainEvent;
import java.time.Instant;
import java.util.UUID;

public record ConstructionContractTerminated(
        UUID eventId, Instant occurredAt, UUID contractId, UUID projectId, String reason
) implements DomainEvent {
    @Override public String eventType() { return "construction.contract-terminated"; }
}
