package tech.kayys.numou.construction.domain.variation;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.util.UUID;
import static org.assertj.core.api.Assertions.*;

class ChangeOrderTest {
    @Test
    void reconstitutesPersistedChangeOrderWithoutRaisingCreationEvent() {
        var id = ChangeOrderId.generate();
        var projectId = UUID.randomUUID();
        var contractId = UUID.randomUUID();

        var restored = ChangeOrder.reconstitute(id, projectId, contractId, "CO-RESTORED",
                "Restored variation", ChangeOrderType.DESIGN_CHANGE, "Design revision",
                ChangeOrderStatus.APPROVED);

        assertThat(restored.id()).isEqualTo(id);
        assertThat(restored.projectId()).isEqualTo(projectId);
        assertThat(restored.contractId()).isEqualTo(contractId);
        assertThat(restored.status()).isEqualTo(ChangeOrderStatus.APPROVED);
        assertThat(restored.pullDomainEvents()).isEmpty();
        restored.apply();
        assertThat(restored.status()).isEqualTo(ChangeOrderStatus.APPLIED);
        assertThat(restored.pullDomainEvents()).hasSize(1);
    }

    @Test
    void reconstitutesChangeOrderItemWithPersistedIdentityAndPricing() {
        var id = ChangeOrderItemId.generate();
        var changeOrderId = UUID.randomUUID();
        var boqItemId = UUID.randomUUID();
        var restored = ChangeOrderItem.reconstitute(id, changeOrderId, boqItemId,
                VariationType.ADD_QUANTITY, BigDecimal.valueOf(3), BigDecimal.valueOf(125),
                "m3", java.util.Currency.getInstance("IDR"), "Restored item");

        assertThat(restored.id()).isEqualTo(id);
        assertThat(restored.changeOrderId()).isEqualTo(changeOrderId);
        assertThat(restored.boqItemId()).isEqualTo(boqItemId);
        assertThat(restored.financialImpact().amount()).isEqualByComparingTo("375");
    }

    @Test
    void shouldCreateSubmitReviewAndApproveChangeOrder() {
        var projectId = UUID.randomUUID();
        var changeOrder = ChangeOrder.create(projectId, UUID.randomUUID(), "CO-001", "Foundation Depth Increase",
                ChangeOrderType.FIELD_CONDITION, "Encountered bedrock");

        assertThat(changeOrder.status()).isEqualTo(ChangeOrderStatus.DRAFT);
        assertThat(changeOrder.projectId()).isEqualTo(projectId);
        changeOrder.submit();
        assertThat(changeOrder.status()).isEqualTo(ChangeOrderStatus.SUBMITTED);
        changeOrder.startReview();
        assertThat(changeOrder.status()).isEqualTo(ChangeOrderStatus.UNDER_REVIEW);
        changeOrder.approve();
        assertThat(changeOrder.status()).isEqualTo(ChangeOrderStatus.APPROVED);
        // Approval authorizes the variation but does not yet make it effective.
        assertThat(changeOrder.status()).isNotEqualTo(ChangeOrderStatus.APPLIED);
        changeOrder.apply();
        assertThat(changeOrder.status()).isEqualTo(ChangeOrderStatus.APPLIED);
        assertThat(changeOrder.contractId()).isNotNull();
    }

    @Test
    void shouldApplyOnlyApprovedVariationsAndOnlyOnce() {
        var changeOrder = createChangeOrder();
        assertThatThrownBy(changeOrder::apply).isInstanceOf(IllegalStateException.class);
        changeOrder.submit();
        assertThatThrownBy(changeOrder::apply).isInstanceOf(IllegalStateException.class);
        changeOrder.approve();
        changeOrder.apply();
        assertThat(changeOrder.status()).isEqualTo(ChangeOrderStatus.APPLIED);
        assertThatThrownBy(changeOrder::apply).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> changeOrder.cancel("No longer required"))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void shouldRejectWithMandatoryReason() {
        var changeOrder = createChangeOrder();
        changeOrder.submit();
        assertThatThrownBy(() -> changeOrder.reject("  "))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(changeOrder.status()).isEqualTo(ChangeOrderStatus.SUBMITTED);

        changeOrder.reject("Outside approved scope");
        assertThat(changeOrder.status()).isEqualTo(ChangeOrderStatus.REJECTED);
        assertThat(changeOrder.reason()).isEqualTo("Outside approved scope");
    }

    @Test
    void shouldCancelOnlyOpenChangeOrdersWithReason() {
        var changeOrder = createChangeOrder();
        assertThatThrownBy(() -> changeOrder.cancel(""))
                .isInstanceOf(IllegalArgumentException.class);
        changeOrder.cancel("Superseded by revised proposal");
        assertThat(changeOrder.status()).isEqualTo(ChangeOrderStatus.CANCELLED);
        assertThatThrownBy(changeOrder::submit).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void shouldPreventInvalidLifecycleTransitions() {
        var changeOrder = createChangeOrder();
        assertThatThrownBy(changeOrder::approve).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(changeOrder::startReview).isInstanceOf(IllegalStateException.class);
        changeOrder.submit();
        assertThatThrownBy(changeOrder::submit).isInstanceOf(IllegalStateException.class);
        changeOrder.approve();
        assertThatThrownBy(() -> changeOrder.reject("No")).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void shouldCalculateIndicativeVariationCostImpact() {
        var changeOrder = createChangeOrder();
        var item = ChangeOrderItem.create(changeOrder.id().value(), UUID.randomUUID(),
                VariationType.ADD_QUANTITY, BigDecimal.valueOf(50), BigDecimal.valueOf(2_000_000),
                "Extra rock excavation");

        assertThat(item.costImpact()).isEqualByComparingTo(BigDecimal.valueOf(100_000_000));
    }

    @Test
    void shouldRequireBoqReferenceExceptForNewItem() {
        var changeOrderId = UUID.randomUUID();
        assertThatThrownBy(() -> ChangeOrderItem.create(changeOrderId, null, VariationType.ADD_QUANTITY,
                BigDecimal.ONE, BigDecimal.TEN, "Additional work"))
                .isInstanceOf(IllegalArgumentException.class);

        var newItem = ChangeOrderItem.create(changeOrderId, null, VariationType.NEW_ITEM,
                BigDecimal.ONE, BigDecimal.TEN, "New BOQ line");
        assertThat(newItem.boqItemId()).isNull();
    }

    @Test
    void shouldRejectZeroQuantityAndNegativeRate() {
        var changeOrderId = UUID.randomUUID();
        assertThatThrownBy(() -> ChangeOrderItem.create(changeOrderId, UUID.randomUUID(),
                VariationType.ADD_QUANTITY, BigDecimal.ZERO, BigDecimal.TEN, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ChangeOrderItem.create(changeOrderId, UUID.randomUUID(),
                VariationType.ADD_QUANTITY, BigDecimal.ONE, BigDecimal.valueOf(-1), null))
                .isInstanceOf(IllegalArgumentException.class);
    }


    @Test
    void shouldCalculateCurrencyAwareVariationImpactOnlyWithMatchingUnits() {
        var changeOrder = createChangeOrder();
        var item = ChangeOrderItem.create(changeOrder.id().value(), UUID.randomUUID(),
                VariationType.ADD_QUANTITY, BigDecimal.valueOf(50), BigDecimal.valueOf(2_000_000),
                "m3", "m3", java.util.Currency.getInstance("IDR"), "Extra excavation");

        assertThat(item.financialImpact().amount()).isEqualByComparingTo("100000000");
        assertThat(item.financialImpact().currency()).isEqualTo(java.util.Currency.getInstance("IDR"));
        assertThat(item.financialImpact().quantityUnit()).isEqualTo("m3");
    }

    @Test
    void shouldRejectMismatchedQuantityAndRateUnits() {
        assertThatThrownBy(() -> ChangeOrderItem.create(UUID.randomUUID(), UUID.randomUUID(),
                VariationType.ADD_QUANTITY, BigDecimal.ONE, BigDecimal.TEN,
                "m3", "hour", java.util.Currency.getInstance("IDR"), "Invalid basis"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void legacyUnpricedItemMustNotBeUsedAsCurrencyAwareImpact() {
        var item = ChangeOrderItem.create(UUID.randomUUID(), UUID.randomUUID(),
                VariationType.ADD_QUANTITY, BigDecimal.ONE, BigDecimal.TEN, "Legacy");
        assertThatThrownBy(item::financialImpact).isInstanceOf(IllegalStateException.class);
    }

    private ChangeOrder createChangeOrder() {
        return ChangeOrder.create(UUID.randomUUID(), UUID.randomUUID(), "CO-TEST", "Test variation",
                ChangeOrderType.OTHER, "Test reason");
    }
}
