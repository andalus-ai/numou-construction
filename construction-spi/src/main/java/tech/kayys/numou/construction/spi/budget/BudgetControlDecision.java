package tech.kayys.numou.construction.spi.budget;

import tech.kayys.numou.foundation.domain.valueobject.Money;
import java.util.Objects;

/** Result of a non-mutating budget availability check. */
public record BudgetControlDecision(
        Outcome outcome,
        Money requestedAmount,
        Money availableAmount,
        String budgetVersionReference,
        String reason
) {
    public BudgetControlDecision {
        Objects.requireNonNull(outcome, "outcome cannot be null");
        Objects.requireNonNull(requestedAmount, "requestedAmount cannot be null");
        Objects.requireNonNull(availableAmount, "availableAmount cannot be null");
        budgetVersionReference = budgetVersionReference == null || budgetVersionReference.isBlank()
                ? null : budgetVersionReference.trim();
        reason = reason == null || reason.isBlank() ? null : reason.trim();
        if (!requestedAmount.currency().equals(availableAmount.currency())) {
            throw new IllegalArgumentException("requested and available amounts must use the same currency");
        }
    }

    public enum Outcome {
        ALLOW,
        WARN,
        BLOCK
    }
}
