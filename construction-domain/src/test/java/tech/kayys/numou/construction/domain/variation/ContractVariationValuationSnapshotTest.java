package tech.kayys.numou.construction.domain.variation;

import org.junit.jupiter.api.Test;
import tech.kayys.numou.construction.domain.contract.ContractValue;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Currency;
import java.util.List;
import java.util.UUID;
import static org.assertj.core.api.Assertions.*;

class ContractVariationValuationSnapshotTest {
    private static final Currency IDR = Currency.getInstance("IDR");

    @Test
    void capturesAdditionsAndDeductionsIntoImmutableContractValueSnapshot() {
        UUID variationId = UUID.randomUUID();
        UUID boqItemId = UUID.randomUUID();
        var addition = ChangeOrderItem.create(variationId, boqItemId, VariationType.ADD_QUANTITY,
                BigDecimal.TEN, BigDecimal.valueOf(100), "m3", "m3", IDR, "Additional excavation");
        var deduction = ChangeOrderItem.create(variationId, boqItemId, VariationType.REDUCE_QUANTITY,
                BigDecimal.valueOf(2), BigDecimal.valueOf(100), "m3", "m3", IDR, "Reduced excavation");

        var snapshot = ContractVariationValuationSnapshot.capture(
                variationId, 1, new ContractValue(BigDecimal.valueOf(1_000), IDR),
                List.of(addition, deduction), Instant.parse("2026-12-25T00:00:00Z"));

        assertThat(snapshot.signedAdjustment()).isEqualByComparingTo("800");
        assertThat(snapshot.revisedContractValue().amount()).isEqualByComparingTo("1800");
        assertThat(snapshot.originalContractValue().amount()).isEqualByComparingTo("1000");
        assertThat(snapshot.variationItemIds()).containsExactly(addition.id().value(), deduction.id().value());
        assertThatThrownBy(() -> snapshot.variationItemIds().add(UUID.randomUUID()))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void rejectsUnpricedItemsAndCurrencyMismatch() {
        UUID variationId = UUID.randomUUID();
        var unpriced = ChangeOrderItem.create(variationId, UUID.randomUUID(), VariationType.NEW_ITEM,
                BigDecimal.ONE, BigDecimal.TEN, "Legacy item");
        assertThatThrownBy(() -> ContractVariationValuationSnapshot.capture(
                variationId, 1, new ContractValue(BigDecimal.valueOf(100), IDR),
                List.of(unpriced), Instant.now())).isInstanceOf(IllegalStateException.class);

        var usd = ChangeOrderItem.create(variationId, UUID.randomUUID(), VariationType.NEW_ITEM,
                BigDecimal.ONE, BigDecimal.TEN, "unit", "unit", Currency.getInstance("USD"), "USD item");
        assertThatThrownBy(() -> ContractVariationValuationSnapshot.capture(
                variationId, 1, new ContractValue(BigDecimal.valueOf(100), IDR),
                List.of(usd), Instant.now())).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsNegativeRevisedContractValue() {
        UUID variationId = UUID.randomUUID();
        var deletion = ChangeOrderItem.create(variationId, UUID.randomUUID(), VariationType.DELETE_ITEM,
                BigDecimal.valueOf(20), BigDecimal.TEN, "unit", "unit", IDR, "Remove scope");
        assertThatThrownBy(() -> ContractVariationValuationSnapshot.capture(
                variationId, 1, new ContractValue(BigDecimal.valueOf(100), IDR),
                List.of(deletion), Instant.now())).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void requiresPositiveRevisionAndConsistentRevisedValue() {
        UUID variationId = UUID.randomUUID();
        assertThatThrownBy(() -> new ContractVariationValuationSnapshot(
                variationId, 0, List.of(UUID.randomUUID()),
                new ContractValue(BigDecimal.valueOf(100), IDR), BigDecimal.TEN,
                new ContractValue(BigDecimal.valueOf(110), IDR), Instant.now()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ContractVariationValuationSnapshot(
                variationId, 1, List.of(UUID.randomUUID()),
                new ContractValue(BigDecimal.valueOf(100), IDR), BigDecimal.TEN,
                new ContractValue(BigDecimal.valueOf(120), IDR), Instant.now()))
                .isInstanceOf(IllegalArgumentException.class);
    }
    @Test
    void rejectsItemsFromAnotherVariation() {
        UUID variationId = UUID.randomUUID();
        var foreignItem = ChangeOrderItem.create(UUID.randomUUID(), UUID.randomUUID(), VariationType.NEW_ITEM,
                BigDecimal.ONE, BigDecimal.TEN, "unit", "unit", IDR, "Foreign item");
        assertThatThrownBy(() -> ContractVariationValuationSnapshot.capture(
                variationId, 1, new ContractValue(BigDecimal.valueOf(100), IDR),
                List.of(foreignItem), Instant.now())).isInstanceOf(IllegalArgumentException.class);
    }
}
