package tech.kayys.numou.construction.domain.variation;

import tech.kayys.numou.construction.domain.variation.event.ChangeOrderApproved;
import tech.kayys.numou.construction.domain.variation.event.ChangeOrderApplied;
import tech.kayys.numou.construction.domain.variation.event.ChangeOrderCancelled;
import tech.kayys.numou.construction.domain.variation.event.ChangeOrderCreated;
import tech.kayys.numou.construction.domain.variation.event.ChangeOrderRejected;
import tech.kayys.numou.construction.domain.variation.event.ChangeOrderReviewStarted;
import tech.kayys.numou.construction.domain.variation.event.ChangeOrderSubmitted;
import tech.kayys.numou.foundation.domain.entity.AbstractAggregateRoot;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public final class ChangeOrder extends AbstractAggregateRoot<ChangeOrderId> {
    private final UUID projectId;
    private final UUID contractId;
    private final String orderNumber;
    private final String title;
    private final ChangeOrderType type;
    private ChangeOrderStatus status;
    private String reason;

    private ChangeOrder(ChangeOrderId id, UUID projectId, UUID contractId, String orderNumber, String title, ChangeOrderType type, String reason, ChangeOrderStatus status) {
        super(id);
        this.projectId = Objects.requireNonNull(projectId, "Project id cannot be null");
        this.contractId = Objects.requireNonNull(contractId, "Construction contract id cannot be null");
        this.orderNumber = requireText(orderNumber, "Order number");
        this.title = requireText(title, "Title");
        this.type = Objects.requireNonNull(type, "Type cannot be null");
        this.reason = normalizeOptionalText(reason);
        this.status = Objects.requireNonNull(status, "Change order status cannot be null");
    }

    public static ChangeOrder create(UUID projectId, UUID contractId, String orderNumber, String title, ChangeOrderType type, String reason) {
        var changeOrder = new ChangeOrder(ChangeOrderId.generate(), projectId, contractId, orderNumber, title, type, reason, ChangeOrderStatus.DRAFT);
        changeOrder.raise(new ChangeOrderCreated(UUID.randomUUID(), Instant.now(), changeOrder.id().value(),
                projectId, contractId, orderNumber, type));
        return changeOrder;
    }

    /**
     * Rehydrates persisted state without emitting a creation/domain event.
     * The adapter must establish tenant, project and contract ownership first.
     */
    public static ChangeOrder reconstitute(
            ChangeOrderId id, UUID projectId, UUID contractId, String orderNumber,
            String title, ChangeOrderType type, String reason, ChangeOrderStatus status) {
        return new ChangeOrder(id, projectId, contractId, orderNumber, title, type, reason, status);
    }

    /** Guards proposal writes against the current aggregate state and aggregate identity. */
    public void assertProposalRevisionAllowed(UUID proposalChangeOrderId) {
        if (!id().value().equals(Objects.requireNonNull(proposalChangeOrderId, "Change order id cannot be null"))) {
            throw new IllegalArgumentException("Proposal belongs to a different change order");
        }
        if (status != ChangeOrderStatus.DRAFT && status != ChangeOrderStatus.SUBMITTED
                && status != ChangeOrderStatus.UNDER_REVIEW) {
            throw new IllegalStateException("Proposal cannot be revised while change order is " + status);
        }
    }

    /** Line-level reviewer decisions are accepted only while the order is under review. */
    public void assertProposalDecisionAllowed(UUID proposalChangeOrderId) {
        if (!id().value().equals(Objects.requireNonNull(proposalChangeOrderId, "Change order id cannot be null"))) {
            throw new IllegalArgumentException("Proposal belongs to a different change order");
        }
        requireStatus(ChangeOrderStatus.UNDER_REVIEW);
    }

    public void submit() {
        requireStatus(ChangeOrderStatus.DRAFT);
        status = ChangeOrderStatus.SUBMITTED;
        raise(new ChangeOrderSubmitted(UUID.randomUUID(), Instant.now(), id().value(), projectId));
    }

    public void startReview() {
        requireStatus(ChangeOrderStatus.SUBMITTED);
        status = ChangeOrderStatus.UNDER_REVIEW;
        raise(new ChangeOrderReviewStarted(UUID.randomUUID(), Instant.now(), id().value(), projectId));
    }

    public void approve() {
        if (status != ChangeOrderStatus.SUBMITTED && status != ChangeOrderStatus.UNDER_REVIEW) {
            throw new IllegalStateException("Change order cannot be approved from " + status);
        }
        status = ChangeOrderStatus.APPROVED;
        raise(new ChangeOrderApproved(UUID.randomUUID(), Instant.now(), id().value(), projectId));
    }

    /** Makes an approved variation effective; approval alone does not change the contract baseline. */
    public void apply() {
        requireStatus(ChangeOrderStatus.APPROVED);
        status = ChangeOrderStatus.APPLIED;
        raise(new ChangeOrderApplied(UUID.randomUUID(), Instant.now(), id().value(), projectId, contractId));
    }

    public void reject(String rejectionReason) {
        if (status != ChangeOrderStatus.SUBMITTED && status != ChangeOrderStatus.UNDER_REVIEW) {
            throw new IllegalStateException("Change order cannot be rejected from " + status);
        }
        reason = requireText(rejectionReason, "Rejection reason");
        status = ChangeOrderStatus.REJECTED;
        raise(new ChangeOrderRejected(UUID.randomUUID(), Instant.now(), id().value(), projectId, reason));
    }

    public void cancel(String cancellationReason) {
        if (status != ChangeOrderStatus.DRAFT && status != ChangeOrderStatus.SUBMITTED
                && status != ChangeOrderStatus.UNDER_REVIEW) {
            throw new IllegalStateException("Change order cannot be cancelled from " + status);
        }
        String normalizedReason = requireText(cancellationReason, "Cancellation reason");
        status = ChangeOrderStatus.CANCELLED;
        raise(new ChangeOrderCancelled(UUID.randomUUID(), Instant.now(), id().value(), projectId, normalizedReason));
    }

    private void requireStatus(ChangeOrderStatus expected) {
        if (status != expected) {
            throw new IllegalStateException("Expected change order status " + expected + " but was " + status);
        }
    }

    private static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " cannot be blank");
        }
        return value.trim();
    }

    private static String normalizeOptionalText(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    public UUID projectId() { return projectId; }
    public UUID contractId() { return contractId; }
    public String orderNumber() { return orderNumber; }
    public String title() { return title; }
    public ChangeOrderType type() { return type; }
    public ChangeOrderStatus status() { return status; }
    public String reason() { return reason; }
}
