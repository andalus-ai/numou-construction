package tech.kayys.numou.construction.domain.variation;

import tech.kayys.numou.foundation.domain.entity.AbstractAggregateRoot;
import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

public final class ChangeOrderItem extends AbstractAggregateRoot<ChangeOrderItemId> {
    private final UUID changeOrderId;
    private final UUID boqItemId;
    private final VariationType variationType;
    private final BigDecimal quantityDelta;
    private final BigDecimal unitRate;
    private final String justification;

    private ChangeOrderItem(
            ChangeOrderItemId id,
            UUID changeOrderId,
            UUID boqItemId,
            VariationType variationType,
            BigDecimal quantityDelta,
            BigDecimal unitRate,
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
        this.justification = justification == null || justification.isBlank() ? null : justification.trim();
    }

    public static ChangeOrderItem create(
            UUID changeOrderId,
            UUID boqItemId,
            VariationType variationType,
            BigDecimal quantityDelta,
            BigDecimal unitRate,
            String justification
    ) {
        return new ChangeOrderItem(ChangeOrderItemId.generate(), changeOrderId, boqItemId, variationType,
                quantityDelta, unitRate, justification);
    }

    /**
     * Returns the indicative construction variation value only.
     * It is not a budget reservation, approved budget revision, invoice, or payment.
     */
    public BigDecimal costImpact() {
        return quantityDelta.multiply(unitRate);
    }

    public UUID changeOrderId() { return changeOrderId; }
    public UUID boqItemId() { return boqItemId; }
    public VariationType variationType() { return variationType; }
    public BigDecimal quantityDelta() { return quantityDelta; }
    public BigDecimal unitRate() { return unitRate; }
    public String justification() { return justification; }
}
