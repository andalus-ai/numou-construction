package tech.kayys.numou.construction.domain.variation;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.util.Currency;
import java.util.List;
import java.util.UUID;
import static org.assertj.core.api.Assertions.*;

class VariationProposalRevisionTest {
    private VariationProposalLine line(BigDecimal amount) {
        return new VariationProposalLine(UUID.randomUUID(), UUID.randomUUID(), amount,
                Currency.getInstance("IDR"), "Additional excavation");
    }

    private ChangeOrder underReview() {
        var order = ChangeOrder.create(UUID.randomUUID(), UUID.randomUUID(), "CO-1",
                "Additional excavation", ChangeOrderType.FIELD_CONDITION, "Site condition");
        order.submit();
        order.startReview();
        return order;
    }

    @Test
    void shouldCreateImmutableSequentialProposalRevisions() {
        var order = underReview();
        var firstLine = line(new BigDecimal("1000"));
        var first = VariationProposalRevision.initial(order, List.of(firstLine));
        var second = VariationProposalRevision.revise(order, first, List.of(line(new BigDecimal("900"))));

        assertThat(first.revisionNumber()).isEqualTo(1);
        assertThat(second.revisionNumber()).isEqualTo(2);
        assertThat(second.supersedesRevisionId()).isEqualTo(first.revisionId());
        assertThat(first.lines()).containsExactly(firstLine);
        assertThatThrownBy(() -> first.lines().add(line(BigDecimal.ONE)))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void shouldRejectMixedCurrencyAndInvalidRevisionLineage() {
        var order = underReview();
        var mixed = List.of(line(BigDecimal.ONE),
                new VariationProposalLine(UUID.randomUUID(), UUID.randomUUID(), BigDecimal.TEN,
                        Currency.getInstance("USD"), "Different currency"));
        assertThatThrownBy(() -> VariationProposalRevision.initial(order, mixed))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldRejectRevisionAfterDecisionOrForAnotherChangeOrder() {
        var order = underReview();
        var revision = VariationProposalRevision.initial(order, List.of(line(BigDecimal.TEN)));
        order.approve();
        assertThatThrownBy(() -> VariationProposalRevision.revise(order, revision, List.of(line(BigDecimal.ONE))))
                .isInstanceOf(IllegalStateException.class);

        var other = underReview();
        assertThatThrownBy(() -> VariationProposalRevision.revise(other, revision, List.of(line(BigDecimal.ONE))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldSupportFullPartialAndRejectedLineDecisionsOnlyDuringReview() {
        var order = underReview();
        var line = line(new BigDecimal("1000"));
        var revision = VariationProposalRevision.initial(order, List.of(line));

        var full = VariationLineApproval.decide(order, revision, line,
                VariationLineApproval.Outcome.APPROVED, new BigDecimal("1000"), null);
        var partial = VariationLineApproval.decide(order, revision, line,
                VariationLineApproval.Outcome.PARTIALLY_APPROVED, new BigDecimal("600"), "Scope reduced");
        var rejected = VariationLineApproval.decide(order, revision, line,
                VariationLineApproval.Outcome.REJECTED, BigDecimal.ZERO, "Insufficient evidence");

        assertThat(full.approvedAmount()).isEqualByComparingTo("1000");
        assertThat(partial.approvedAmount()).isEqualByComparingTo("600");
        assertThat(rejected.approvedAmount()).isEqualByComparingTo("0");
        assertThat(partial.revisionId()).isEqualTo(revision.revisionId());

        order.approve();
        assertThatThrownBy(() -> VariationLineApproval.decide(order, revision, line,
                VariationLineApproval.Outcome.APPROVED, new BigDecimal("1000"), null))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void shouldRejectDecisionsThatExceedOrMisstateProposalAmount() {
        var order = underReview();
        var line = line(new BigDecimal("1000"));
        var revision = VariationProposalRevision.initial(order, List.of(line));

        assertThatThrownBy(() -> VariationLineApproval.decide(order, revision, line,
                VariationLineApproval.Outcome.APPROVED, new BigDecimal("900"), null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> VariationLineApproval.decide(order, revision, line,
                VariationLineApproval.Outcome.PARTIALLY_APPROVED, new BigDecimal("1000"), "No reduction"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> VariationLineApproval.decide(order, revision, line,
                VariationLineApproval.Outcome.REJECTED, BigDecimal.ONE, "Rejected"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldRequireDecisionReasonsForPartialApprovalAndRejection() {
        var order = underReview();
        var line = line(new BigDecimal("1000"));
        var revision = VariationProposalRevision.initial(order, List.of(line));

        assertThatThrownBy(() -> VariationLineApproval.decide(order, revision, line,
                VariationLineApproval.Outcome.PARTIALLY_APPROVED, new BigDecimal("500"), " "))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> VariationLineApproval.decide(order, revision, line,
                VariationLineApproval.Outcome.REJECTED, BigDecimal.ZERO, null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
