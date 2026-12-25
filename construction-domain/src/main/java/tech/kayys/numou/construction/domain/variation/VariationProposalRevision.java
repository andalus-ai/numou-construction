package tech.kayys.numou.construction.domain.variation;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Immutable snapshot of a construction variation proposal. Revisions supersede, but never mutate, earlier proposals. */
public record VariationProposalRevision(
        UUID revisionId,
        UUID changeOrderId,
        int revisionNumber,
        UUID supersedesRevisionId,
        List<VariationProposalLine> lines,
        Instant createdAt
) {
    public VariationProposalRevision {
        Objects.requireNonNull(revisionId, "Revision id cannot be null");
        Objects.requireNonNull(changeOrderId, "Change order id cannot be null");
        if (revisionNumber < 1) throw new IllegalArgumentException("Revision number must be positive");
        if (revisionNumber == 1 && supersedesRevisionId != null) {
            throw new IllegalArgumentException("Initial revision cannot supersede another revision");
        }
        if (revisionNumber > 1 && supersedesRevisionId == null) {
            throw new IllegalArgumentException("Revised proposal must identify the revision it supersedes");
        }
        lines = List.copyOf(Objects.requireNonNull(lines, "Proposal lines cannot be null"));
        if (lines.isEmpty()) throw new IllegalArgumentException("Proposal must contain at least one line");
        if (lines.stream().map(VariationProposalLine::lineId).distinct().count() != lines.size()) {
            throw new IllegalArgumentException("Proposal line ids must be unique");
        }
        if (lines.stream().map(VariationProposalLine::currency).distinct().count() != 1) {
            throw new IllegalArgumentException("A proposal revision must use one currency");
        }
        Objects.requireNonNull(createdAt, "Creation time cannot be null");
    }

    public static VariationProposalRevision initial(ChangeOrder changeOrder, List<VariationProposalLine> lines) {
        Objects.requireNonNull(changeOrder, "Change order cannot be null");
        changeOrder.assertProposalRevisionAllowed(changeOrder.id().value());
        return new VariationProposalRevision(UUID.randomUUID(), changeOrder.id().value(), 1, null, lines, Instant.now());
    }

    public static VariationProposalRevision revise(
            ChangeOrder changeOrder, VariationProposalRevision previous, List<VariationProposalLine> replacementLines) {
        Objects.requireNonNull(changeOrder, "Change order cannot be null");
        Objects.requireNonNull(previous, "Previous revision cannot be null");
        changeOrder.assertProposalRevisionAllowed(previous.changeOrderId());
        return new VariationProposalRevision(UUID.randomUUID(), previous.changeOrderId(),
                previous.revisionNumber() + 1, previous.revisionId(), replacementLines, Instant.now());
    }
}
