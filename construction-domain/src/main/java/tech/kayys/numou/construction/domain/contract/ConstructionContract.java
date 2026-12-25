package tech.kayys.numou.construction.domain.contract;

import tech.kayys.numou.construction.domain.contract.event.ConstructionContractActivated;
import tech.kayys.numou.construction.domain.contract.event.ConstructionContractClosed;
import tech.kayys.numou.construction.domain.contract.event.ConstructionContractCreated;
import tech.kayys.numou.construction.domain.contract.event.ConstructionContractSuspended;
import tech.kayys.numou.construction.domain.contract.event.ConstructionContractTerminated;
import tech.kayys.numou.foundation.domain.entity.AbstractAggregateRoot;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public final class ConstructionContract extends AbstractAggregateRoot<ConstructionContractId> {
    private final UUID projectId;
    private final String contractNumber;
    private final String title;
    private final ContractParty client;
    private final ContractParty contractor;
    private final ContractValue originalValue;
    private ContractStatus status;

    private ConstructionContract(
            ConstructionContractId id,
            UUID projectId,
            String contractNumber,
            String title,
            ContractParty client,
            ContractParty contractor,
            ContractValue originalValue,
            ContractStatus status
    ) {
        super(id);
        this.projectId = Objects.requireNonNull(projectId, "Project id cannot be null");
        this.contractNumber = requireText(contractNumber, "Contract number");
        this.title = requireText(title, "Title");
        this.client = Objects.requireNonNull(client, "Client party cannot be null");
        this.contractor = Objects.requireNonNull(contractor, "Contractor party cannot be null");
        this.originalValue = Objects.requireNonNull(originalValue, "Original value cannot be null");
        if (client.organizationRefId().equals(contractor.organizationRefId())) {
            throw new IllegalArgumentException("Client and contractor must be different parties");
        }
        if (client.role() != ContractPartyRole.CLIENT) {
            throw new IllegalArgumentException("Client party must have CLIENT role");
        }
        if (contractor.role() != ContractPartyRole.MAIN_CONTRACTOR) {
            throw new IllegalArgumentException("Contractor party must have MAIN_CONTRACTOR role");
        }
        this.status = Objects.requireNonNull(status, "Contract status cannot be null");
    }

    public static ConstructionContract create(
            UUID projectId,
            String contractNumber,
            String title,
            ContractParty client,
            ContractParty contractor,
            ContractValue originalValue
    ) {
        var contract = new ConstructionContract(
                ConstructionContractId.generate(), projectId, contractNumber,
                title, client, contractor, originalValue, ContractStatus.DRAFT
        );
        contract.raise(new ConstructionContractCreated(
                UUID.randomUUID(), Instant.now(), contract.id().value(),
                projectId, contractNumber
        ));
        return contract;
    }

    /**
     * Rehydrates persisted state without emitting a creation/domain event.
     * Persistence adapters must call this only after tenant-scoped ownership checks.
     */
    public static ConstructionContract reconstitute(
            ConstructionContractId id, UUID projectId, String contractNumber, String title,
            ContractParty client, ContractParty contractor, ContractValue originalValue,
            ContractStatus status) {
        return new ConstructionContract(id, projectId, contractNumber, title,
                client, contractor, originalValue, status);
    }

    public void activate() {
        requireStatus(ContractStatus.DRAFT, ContractStatus.SUSPENDED);
        status = ContractStatus.ACTIVE;
        raise(new ConstructionContractActivated(
                UUID.randomUUID(), Instant.now(), id().value(), projectId
        ));
    }

    public void suspend(String reason) {
        requireStatus(ContractStatus.ACTIVE);
        String normalizedReason = requireText(reason, "Suspension reason");
        status = ContractStatus.SUSPENDED;
        raise(new ConstructionContractSuspended(
                UUID.randomUUID(), Instant.now(), id().value(), projectId, normalizedReason
        ));
    }

    public void terminate(String reason) {
        requireStatus(ContractStatus.ACTIVE, ContractStatus.SUSPENDED);
        String normalizedReason = requireText(reason, "Termination reason");
        status = ContractStatus.TERMINATED;
        raise(new ConstructionContractTerminated(
                UUID.randomUUID(), Instant.now(), id().value(), projectId, normalizedReason
        ));
    }

    /**
     * Closes a contract after its execution/closeout obligations have been
     * discharged. This state transition is not a payment-settlement signal.
     */
    public void close() {
        requireStatus(ContractStatus.ACTIVE, ContractStatus.SUSPENDED);
        status = ContractStatus.CLOSED;
        raise(new ConstructionContractClosed(
                UUID.randomUUID(), Instant.now(), id().value(), projectId
        ));
    }

    private void requireStatus(ContractStatus... allowed) {
        for (ContractStatus candidate : allowed) {
            if (status == candidate) {
                return;
            }
        }
        throw new IllegalStateException("Contract cannot transition from " + status);
    }

    private static String requireText(String value, String field) {
        Objects.requireNonNull(value, field + " cannot be null");
        String normalized = value.trim();
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException(field + " cannot be blank");
        }
        return normalized;
    }

    public UUID projectId() { return projectId; }
    public String contractNumber() { return contractNumber; }
    public String title() { return title; }
    public ContractParty client() { return client; }
    public ContractParty contractor() { return contractor; }
    public ContractValue originalValue() { return originalValue; }
    public ContractStatus status() { return status; }
}
