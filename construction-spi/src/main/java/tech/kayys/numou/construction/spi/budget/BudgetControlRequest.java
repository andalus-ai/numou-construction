package tech.kayys.numou.construction.spi.budget;

import tech.kayys.numou.foundation.domain.valueobject.Money;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * A read-only budget availability inquiry for a proposed construction variation.
 * The budget reference and account/dimensions are opaque to Construction.
 */
public record BudgetControlRequest(
        UUID projectId,
        UUID changeOrderId,
        String budgetReference,
        String accountCode,
        Map<String, String> dimensions,
        int fiscalYear,
        int periodNumber,
        Money proposedImpact,
        String idempotencyKey,
        String correlationId
) {
    public BudgetControlRequest {
        Objects.requireNonNull(projectId, "projectId cannot be null");
        Objects.requireNonNull(changeOrderId, "changeOrderId cannot be null");
        budgetReference = requireText(budgetReference, "budgetReference");
        accountCode = requireText(accountCode, "accountCode");
        dimensions = dimensions == null ? Map.of() : Map.copyOf(dimensions);
        if (fiscalYear < 1900 || fiscalYear > 9999) {
            throw new IllegalArgumentException("fiscalYear is invalid");
        }
        if (periodNumber < 1 || periodNumber > 12) {
            throw new IllegalArgumentException("periodNumber must be between 1 and 12");
        }
        Objects.requireNonNull(proposedImpact, "proposedImpact cannot be null");
        if (proposedImpact.amount().signum() <= 0) {
            throw new IllegalArgumentException("proposedImpact must be positive");
        }
        idempotencyKey = requireText(idempotencyKey, "idempotencyKey");
        correlationId = requireText(correlationId, "correlationId");
    }

    private static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " cannot be blank");
        }
        return value.trim();
    }
}
