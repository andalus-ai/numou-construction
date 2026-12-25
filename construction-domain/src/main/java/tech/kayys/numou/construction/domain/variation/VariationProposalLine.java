package tech.kayys.numou.construction.domain.variation;

import java.math.BigDecimal;
import java.util.Currency;
import java.util.Objects;
import java.util.UUID;

/** Immutable line snapshot captured in a submitted proposal revision. */
public record VariationProposalLine(
        UUID lineId,
        UUID sourceChangeOrderItemId,
        BigDecimal proposedAmount,
        Currency currency,
        String description
) {
    public VariationProposalLine {
        Objects.requireNonNull(lineId, "Proposal line id cannot be null");
        Objects.requireNonNull(sourceChangeOrderItemId, "Source change-order item id cannot be null");
        Objects.requireNonNull(proposedAmount, "Proposed amount cannot be null");
        Objects.requireNonNull(currency, "Currency cannot be null");
        if (proposedAmount.signum() < 0) throw new IllegalArgumentException("Proposed amount cannot be negative");
        if (description == null || description.isBlank()) throw new IllegalArgumentException("Description cannot be blank");
        description = description.trim();
    }
}
