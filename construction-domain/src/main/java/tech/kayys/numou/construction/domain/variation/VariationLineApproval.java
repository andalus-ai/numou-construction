package tech.kayys.numou.construction.domain.variation;

import java.math.BigDecimal;
import java.util.Currency;
import java.util.Objects;
import java.util.UUID;

/** Immutable reviewer decision for one line in one proposal revision. */
public record VariationLineApproval(
        UUID revisionId,
        UUID lineId,
        Outcome outcome,
        BigDecimal approvedAmount,
        Currency currency,
        String reason
) {
    public enum Outcome { APPROVED, PARTIALLY_APPROVED, REJECTED }

    public VariationLineApproval {
        Objects.requireNonNull(revisionId, "Revision id cannot be null");
        Objects.requireNonNull(lineId, "Line id cannot be null");
        Objects.requireNonNull(outcome, "Outcome cannot be null");
        Objects.requireNonNull(approvedAmount, "Approved amount cannot be null");
        Objects.requireNonNull(currency, "Currency cannot be null");
        if (approvedAmount.signum() < 0) throw new IllegalArgumentException("Approved amount cannot be negative");
        if (outcome == Outcome.REJECTED && approvedAmount.signum() != 0) {
            throw new IllegalArgumentException("Rejected line must have zero approved amount");
        }
        if (outcome == Outcome.PARTIALLY_APPROVED && approvedAmount.signum() == 0) {
            throw new IllegalArgumentException("Partial approval must approve a positive amount");
        }
        if (reason != null) reason = reason.isBlank() ? null : reason.trim();
        if (outcome != Outcome.APPROVED && (reason == null || reason.isBlank())) {
            throw new IllegalArgumentException("Partial approval and rejection require a reason");
        }
    }

    public static VariationLineApproval decide(
            VariationProposalRevision revision, VariationProposalLine line,
            Outcome outcome, BigDecimal approvedAmount, String reason) {
        Objects.requireNonNull(revision, "Revision cannot be null");
        Objects.requireNonNull(line, "Proposal line cannot be null");
        if (!revision.lines().contains(line)) throw new IllegalArgumentException("Line does not belong to revision");
        if (approvedAmount.compareTo(line.proposedAmount()) > 0) {
            throw new IllegalArgumentException("Approved amount cannot exceed proposed amount");
        }
        if (line.currency() == null) throw new IllegalArgumentException("Line currency is required");
        return new VariationLineApproval(revision.revisionId(), line.lineId(), outcome,
                approvedAmount, line.currency(), reason);
    }
}
