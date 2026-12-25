package tech.kayys.numou.construction.spi.budget;

import org.junit.jupiter.api.Test;
import tech.kayys.numou.foundation.domain.valueobject.Money;
import java.util.Map;
import java.math.BigDecimal;
import java.util.UUID;
import static org.assertj.core.api.Assertions.*;

class BudgetControlContractTest {
    @Test
    void shouldBuildImmutableBudgetInquiry() {
        var dimensions = new java.util.HashMap<String, String>();
        dimensions.put("project", "capital-works");
        var request = new BudgetControlRequest(
                UUID.randomUUID(), UUID.randomUUID(), "budget-ref-01", "CAPEX",
                dimensions, 2027, 3, Money.of(new BigDecimal("125000000"), "IDR"),
                "variation:co-001:v1", "correlation-001");

        dimensions.put("project", "mutated");
        assertThat(request.dimensions()).containsEntry("project", "capital-works");
        assertThatThrownBy(() -> request.dimensions().put("x", "y"))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void shouldRejectInvalidPeriodAndNonPositiveImpact() {
        assertThatThrownBy(() -> new BudgetControlRequest(
                UUID.randomUUID(), UUID.randomUUID(), "budget-ref", "CAPEX", Map.of(),
                2027, 13, Money.of(BigDecimal.ONE, "IDR"), "idem", "corr"))
                .isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> new BudgetControlRequest(
                UUID.randomUUID(), UUID.randomUUID(), "budget-ref", "CAPEX", Map.of(),
                2027, 1, Money.of(BigDecimal.ZERO, "IDR"), "idem", "corr"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldRequireSameCurrencyInDecision() {
        assertThatThrownBy(() -> new BudgetControlDecision(
                BudgetControlDecision.Outcome.ALLOW,
                Money.of(new BigDecimal("100"), "IDR"), Money.of(new BigDecimal("100"), "USD"), "v1", "available"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
