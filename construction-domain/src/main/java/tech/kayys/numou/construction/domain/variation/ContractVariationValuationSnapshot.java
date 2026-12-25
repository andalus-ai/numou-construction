package tech.kayys.numou.construction.domain.variation;

import tech.kayys.numou.construction.domain.contract.ContractValue;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Currency;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Immutable commercial valuation captured when a construction variation is applied.
 * This is a contract amendment valuation snapshot, not a Finance posting or payment.
 */
public record ContractVariationValuationSnapshot(
        UUID variationId,
        int revision,
        List<UUID> variationItemIds,
        ContractValue originalContractValue,
        BigDecimal signedAdjustment,
        ContractValue revisedContractValue,
        Instant appliedAt
) {
    public ContractVariationValuationSnapshot {
        Objects.requireNonNull(variationId, "Variation id cannot be null");
        if (revision < 1) throw new IllegalArgumentException("Valuation revision must be positive");
        variationItemIds = List.copyOf(Objects.requireNonNull(variationItemIds, "Variation item ids cannot be null"));
        if (variationItemIds.isEmpty() || variationItemIds.stream().anyMatch(Objects::isNull)
                || variationItemIds.stream().distinct().count() != variationItemIds.size()) {
            throw new IllegalArgumentException("At least one valid variation item is required");
        }
        Objects.requireNonNull(originalContractValue, "Original contract value cannot be null");
        Objects.requireNonNull(signedAdjustment, "Signed adjustment cannot be null");
        Objects.requireNonNull(revisedContractValue, "Revised contract value cannot be null");
        Objects.requireNonNull(appliedAt, "Applied timestamp cannot be null");
        if (!originalContractValue.currency().equals(revisedContractValue.currency())) {
            throw new IllegalArgumentException("Original and revised contract currencies must match");
        }
        if (originalContractValue.amount().add(signedAdjustment)
                .compareTo(revisedContractValue.amount()) != 0) {
            throw new IllegalArgumentException("Revised contract value must equal original value plus adjustment");
        }
        if (signedAdjustment.signum() == 0) {
            throw new IllegalArgumentException("Applied variation must have a non-zero valuation");
        }
    }

    /**
     * Creates a snapshot from priced variation items. Reductions/deletions are
     * negative adjustments; additions are positive; rate adjustments retain
     * the sign of their explicitly valued item.
     */
    public static ContractVariationValuationSnapshot capture(
            UUID variationId,
            int revision,
            ContractValue originalContractValue,
            List<ChangeOrderItem> items,
            Instant appliedAt
    ) {
        Objects.requireNonNull(items, "Variation items cannot be null");
        if (items.isEmpty()) throw new IllegalArgumentException("At least one variation item is required");

        Currency currency = Objects.requireNonNull(originalContractValue, "Original contract value cannot be null").currency();
        BigDecimal adjustment = BigDecimal.ZERO;
        var itemIds = new java.util.ArrayList<UUID>();

        for (ChangeOrderItem item : items) {
            Objects.requireNonNull(item, "Variation item cannot be null");
            if (!variationId.equals(item.changeOrderId())) {
                throw new IllegalArgumentException("Every variation item must belong to the captured variation");
            }
            var impact = item.financialImpact();
            if (!currency.equals(impact.currency())) {
                throw new IllegalArgumentException("Variation item currency must match contract currency");
            }
            BigDecimal amount = impact.amount();
            switch (item.variationType()) {
                case ADD_QUANTITY, NEW_ITEM -> amount = amount.abs();
                case REDUCE_QUANTITY, DELETE_ITEM -> amount = amount.abs().negate();
                case RATE_ADJUSTMENT -> { /* Explicit signed amount is authoritative. */ }
            }
            adjustment = adjustment.add(amount);
            itemIds.add(item.id().value());
        }

        BigDecimal revisedAmount = originalContractValue.amount().add(adjustment);
        if (revisedAmount.signum() < 0) {
            throw new IllegalArgumentException("Variation cannot reduce contract value below zero");
        }
        var revised = new ContractValue(revisedAmount, currency);
        return new ContractVariationValuationSnapshot(
                variationId, revision, itemIds, originalContractValue, adjustment, revised, appliedAt);
    }
}
