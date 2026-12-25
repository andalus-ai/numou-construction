package tech.kayys.numou.construction.domain.variation;

import tech.kayys.numou.foundation.domain.entity.AbstractAggregateRoot;
import java.math.BigDecimal;
import java.util.Currency;
import java.util.Objects;
import java.util.UUID;

public final class ChangeOrderItem extends AbstractAggregateRoot<ChangeOrderItemId> {
    private final UUID changeOrderId;
    private final UUID boqItemId;
    private final VariationType variationType;
    private final BigDecimal quantityDelta;
    private final BigDecimal unitRate;
    private final String quantityUnit;
    private final Currency currency;
    private final String justification;

    private ChangeOrderItem(
            ChangeOrderItemId id,
            UUID changeOrderId,
            UUID boqItemId,
            VariationType variationType,
            BigDecimal quantityDelta,
            BigDecimal unitRate,
            String quantityUnit,
            Currency currency,
            String justification
    ) {
        super(id);
        this.changeOrderId = Objects.requireNonNull(changeOrderId, "Change order id cannot be null");
        this.variationType = Objects.requireNonNull(variationType, "Variation type cannot be null");
        if (variationType != VariationType.NEW_ITEM && boqItemId == null) {
            throw new IllegalArgumentException("A BOQ item reference is required for this variation type");
        }
        this.boqItemId = boqItemId;
        this.quantityDelta = Objects.requireNonNull(quantityDelta, "Quantity delta cannot be null");
        if (quantityDelta.compareTo(BigDecimal.ZERO) == 0) {
            throw new IllegalArgumentException("Quantity delta cannot be zero");
        }
        this.unitRate = Objects.requireNonNull(unitRate, "Unit rate cannot be null");
        if (unitRate.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Unit rate cannot be negative");
        }
        if ((quantityUnit == null) != (currency == null)) {
            throw new IllegalArgumentException("Quantity unit and currency must be supplied together");
        }
        this.quantityUnit = quantityUnit == null ? null : requireText(quantityUnit, "Quantity unit");
        this.currency = currency;
        this.justification = justification == null || justification.isBlank() ? null : justification.trim();
    }

    /**
     * Legacy factory retained for existing callers. Its amount is unpriced because
     * currency and unit basis have not been supplied; use the currency-aware overload.
     */
    public static ChangeOrderItem create(
            UUID changeOrderId, UUID boqItemId, VariationType variationType,
            BigDecimal quantityDelta, BigDecimal unitRate, String justification
    ) {
        return new ChangeOrderItem(ChangeOrderItemId.generate(), changeOrderId, boqItemId, variationType,
                quantityDelta, unitRate, null, null, justification);
    }

    public static ChangeOrderItem create(
            UUID changeOrderId, UUID boqItemId, VariationType variationType,
            BigDecimal quantityDelta, BigDecimal unitRate, String quantityUnit,
            String rateUnit, Currency currency, String justification
    ) {
        VariationFinancialImpact.calculate(quantityDelta, unitRate, quantityUnit, rateUnit, currency);
        return new ChangeOrderItem(ChangeOrderItemId.generate(), changeOrderId, boqItemId, variationType,
                quantityDelta, unitRate, quantityUnit, currency, justification);
    }

    /**
     * Rehydrates an item with its persisted identity without emitting domain events.
     * Unpriced legacy rows remain representable but cannot be used for valuation.
     */
    public static ChangeOrderItem reconstitute(
            ChangeOrderItemId id, UUID changeOrderId, UUID boqItemId, VariationType variationType,
            BigDecimal quantityDelta, BigDecimal unitRate, String quantityUnit,
            Currency currency, String justification) {
        return new ChangeOrderItem(id, changeOrderId, boqItemId, variationType,
                quantityDelta, unitRate, quantityUnit, currency, justification);
    }

    /**
     * Legacy numeric calculation only. It has no currency or unit guarantee and
     * must not be used as a budget-control amount.
     */
    @Deprecated
    public BigDecimal costImpact() {
        return quantityDelta.multiply(unitRate);
    }

    public VariationFinancialImpact financialImpact() {
        if (currency == null || quantityUnit == null) {
            throw new IllegalStateException("Currency and quantity unit are required for a financial impact");
        }
        return VariationFinancialImpact.calculate(quantityDelta, unitRate, quantityUnit, quantityUnit, currency);
    }

    private static String requireText(String value, String field) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException(field + " cannot be blank");
        return value.trim();
    }

    public UUID changeOrderId() { return changeOrderId; }
    public UUID boqItemId() { return boqItemId; }
    public VariationType variationType() { return variationType; }
    public BigDecimal quantityDelta() { return quantityDelta; }
    public BigDecimal unitRate() { return unitRate; }
    public String quantityUnit() { return quantityUnit; }
    public Currency currency() { return currency; }
    public String justification() { return justification; }
}
