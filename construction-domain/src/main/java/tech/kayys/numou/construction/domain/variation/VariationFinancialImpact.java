package tech.kayys.numou.construction.domain.variation;

import java.math.BigDecimal;
import java.util.Currency;
import java.util.Objects;

/**
 * Currency-aware, indicative financial impact of a construction variation.
 * This value is not a budget commitment, contract amendment, invoice, or payment.
 */
public record VariationFinancialImpact(
        BigDecimal amount,
        Currency currency,
        String quantityUnit
) {
    public VariationFinancialImpact {
        Objects.requireNonNull(amount, "Impact amount cannot be null");
        Objects.requireNonNull(currency, "Impact currency cannot be null");
        if (quantityUnit == null || quantityUnit.isBlank()) {
            throw new IllegalArgumentException("Quantity unit cannot be blank");
        }
        quantityUnit = quantityUnit.trim();
    }

    public static VariationFinancialImpact calculate(
            BigDecimal quantityDelta,
            BigDecimal unitRate,
            String quantityUnit,
            String rateUnit,
            Currency currency
    ) {
        Objects.requireNonNull(quantityDelta, "Quantity delta cannot be null");
        Objects.requireNonNull(unitRate, "Unit rate cannot be null");
        if (unitRate.signum() < 0) {\n            throw new IllegalArgumentException("Unit rate cannot be negative");\n        }\n        Objects.requireNonNull(currency, "Impact currency cannot be null");\n        if (rateUnit == null || rateUnit.isBlank()) {
            throw new IllegalArgumentException("Rate unit cannot be blank");
        }
        if (quantityUnit == null || !quantityUnit.trim().equals(rateUnit.trim())) {
            throw new IllegalArgumentException("Quantity unit and rate unit must match");
        }
        return new VariationFinancialImpact(quantityDelta.multiply(unitRate), currency, quantityUnit);
    }
}
