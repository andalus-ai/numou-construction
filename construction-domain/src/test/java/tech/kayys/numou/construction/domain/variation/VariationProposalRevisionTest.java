package tech.kayys.numou.construction.domain.variation;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Currency;
import java.util.List;
import java.util.UUID;
import static org.assertj.core.api.Assertions.*;

class VariationProposalRevisionTest {
    private VariationProposalLine line(BigDecimal amount) {
        return new VariationProposalLine(UUID.randomUUID(), UUID.randomUUID(), amount,
                Currency.getInstance("IDR"), "Additional excavation");
    }

    @Test
    void shouldCreateImmutableSequentialProposalRevisions() {
        var firstLine = line(new BigDecimal("1000"));
        var first = VariationProposalRevision.initial(UUID.randomUUID(), List.of(firstLine));
        var second = VariationProposalRevision.revise(first, List.of(line(new BigDecimal("900"))));

        assertThat(first.revisionNumber()).isEqualTo(1);
        assertThat(second.revisionNumber()).isEqualTo(2);
        assertThat(second.supersedesRevisionId()).isEqualTo(first.revisionId());
        assertThat(first.lines()).containsExactly(firstLine);
        assertThatThrownBy(() -> first.lines().add(line(BigDecimal.ONE)))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void shouldRejectMixedCurrencyAndInvalidRevisionLineage() {
        var id = UUID.randomUUID();
        var mixed = List.of(line(BigDecimal.ONE),
                new VariationProposalLine(UUID.randomUUID(), UUID.randomUUID(), BigDecimal.TEN,
                        Currency.getInstance("USD"), "Different currency"));
        assertThatThrownBy(() -> VariationProposalRevision.initial(id, mixed))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new VariationProposalRevision(UUID.randomUUID(), id, 2, null,
                List.of(line(BigDecimal.ONE)), Instant.now()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldSupportFullPartialAndRejectedLineDecisions() {
        var line = line(new BigDecimal("1000"));
        var revision = VariationProposalRevision.initial(UUID.randomUUID(), List.of(line));

        var full = VariationLineApproval.decide(revision, line,
                VariationLineApproval.Outcome.APPROVED, new BigDecimal("1000"), null);
        var partial = VariationLineApproval.decide(revision, line,
                VariationLineApproval.Outcome.PARTIALLY_APPROVED, new BigDecimal("600"), "Scope reduced");
        var rejected = VariationLineApproval.decide(revision, line,
                VariationLineApproval.Outcome.REJECTED, BigDecimal.ZERO, "Insufficient evidence");

        assertThat(full.approvedAmount()).isEqualByComparingTo("1000");
        assertThat(partial.approvedAmount()).isEqualByComparingTo("600");
        assertThat(rejected.approvedAmount()).isEqualByComparingTo("0");
        assertThat(partial.revisionId()).isEqualTo(revision.revisionId());
    }

    @Test
    void shouldRejectDecisionsThatExceedOrMisstateProposalAmount() {
        var line = line(new BigDecimal("1000"));
        var revision = VariationProposalRevision.initial(UUID.randomUUID(), List.of(line));

        assertThatThrownBy(() -> VariationLineApproval.decide(revision, line,
                VariationLineApproval.Outcome.APPROVED, new BigDecimal("900"), null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> VariationLineApproval.decide(revision, line,
                VariationLineApproval.Outcome.PARTIALLY_APPROVED, new BigDecimal("1000"), "No reduction"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> VariationLineApproval.decide(revision, line,
                VariationLineApproval.Outcome.REJECTED, BigDecimal.ONE, "Rejected"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldRequireDecisionReasonsForPartialApprovalAndRejection() {
        var line = line(new BigDecimal("1000"));
        var revision = VariationProposalRevision.initial(UUID.randomUUID(), List.of(line));

        assertThatThrownBy(() -> VariationLineApproval.decide(revision, line,
                VariationLineApproval.Outcome.PARTIALLY_APPROVED, new BigDecimal("500"), " "))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> VariationLineApproval.decide(revision, line,
                VariationLineApproval.Outcome.REJECTED, BigDecimal.ZERO, null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
