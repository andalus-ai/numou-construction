package tech.kayys.numou.construction.application.variation;

import io.smallrye.mutiny.Uni;
import tech.kayys.numou.construction.domain.variation.ChangeOrder;
import tech.kayys.numou.construction.domain.variation.VariationLineApproval;
import tech.kayys.numou.construction.domain.variation.VariationProposalLine;
import tech.kayys.numou.construction.domain.variation.VariationProposalRevision;
import tech.kayys.numou.construction.spi.idempotency.TransactionalCommandRunner;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Application orchestration for construction variation proposal revisions and
 * line-level review decisions. This service deliberately does not approve or
 * apply the ChangeOrder aggregate and never calls Budget or Finance commands.
 */
public final class VariationProposalCommandService {
    private final TransactionalCommandRunner transactions;
    private final VariationProposalCommandContext commandContext;

    public VariationProposalCommandService(
            TransactionalCommandRunner transactions,
            VariationProposalCommandContext commandContext) {
        this.transactions = Objects.requireNonNull(transactions, "transactions");
        this.commandContext = Objects.requireNonNull(commandContext, "commandContext");
    }

    public Uni<VariationProposalRevision> appendRevision(
            UUID changeOrderId, List<VariationProposalLine> lines, String idempotencyKey) {
        Objects.requireNonNull(changeOrderId, "changeOrderId");
        List<VariationProposalLine> snapshot = List.copyOf(Objects.requireNonNull(lines, "lines"));
        requireKey(idempotencyKey);
        commandContext.validate();
        return transactions.inTransaction(tx -> {
            var access = tx.changeOrders();
            ChangeOrder aggregate = Objects.requireNonNull(
                    access.findForUpdate(commandContext.tenantId(), changeOrderId), "Change order not found");
            access.requireCanRevise(commandContext.tenantId(), changeOrderId, commandContext.actorId());
            aggregate.assertProposalRevisionAllowed(changeOrderId);
            var store = tx.variationProposals();
            return access.findForUpdate(commandContext.tenantId(), changeOrderId)
                    .onItem().ifNull().failWith(() -> new IllegalStateException("Change order not found"))
                    .onItem().transformToUni(aggregate ->
                            access.requireCanRevise(commandContext.tenantId(), changeOrderId, commandContext.actorId())
                                    .onItem().transformToUni(ignored -> {
                                        aggregate.assertProposalRevisionAllowed(changeOrderId);
                                        return store.findRevisionByIdempotencyKey(commandContext.tenantId(), idempotencyKey)
                                                .onItem().transformToUni(replay -> {
                                                    if (replay.isPresent()) {
                                                        VariationProposalRevision persisted = replay.orElseThrow();
                                                        if (!persisted.changeOrderId().equals(changeOrderId)
                                                                || !persisted.lines().equals(snapshot)) {
                                                            throw new IllegalStateException(
                                                                    "Idempotency key was already used for a different proposal payload");
                                                        }
                                                        return Uni.createFrom().item(persisted);
                                                    }
                                                    return store.findCurrent(commandContext.tenantId(), changeOrderId)
                                                            .onItem().transformToUni(current -> {
                                                                VariationProposalRevision revision = current
                                                                        .map(previous -> VariationProposalRevision.revise(aggregate, previous, snapshot))
                                                                        .orElseGet(() -> VariationProposalRevision.initial(aggregate, snapshot));
                                                                UUID expected = current.map(VariationProposalRevision::revisionId).orElse(null);
                                                                return store.appendRevision(commandContext.tenantId(), revision,
                                                                                expected, idempotencyKey)
                                                                        .onItem().transformToUni(appended -> {
                                                                            if (!appended) {
                                                                                throw new IllegalStateException(
                                                                                        "Proposal revision was not appended; the key may have been reused with a different payload or the proposal changed");
                                                                            }
                                                                            return store.findRevisionByIdempotencyKey(
                                                                                            commandContext.tenantId(), idempotencyKey)
                                                                                    .onItem().transform(saved -> saved.orElseThrow(() ->
                                                                                            new IllegalStateException(
                                                                                                    "Committed proposal revision could not be reloaded")));
                                                                        });
                                                            });
                                                });
                                    }));
        });
    }

    public Uni<VariationLineApproval> recordDecision(
            UUID changeOrderId, UUID revisionId, UUID lineId,
            VariationLineApproval.Outcome outcome, BigDecimal approvedAmount,
            String reason, String idempotencyKey) {
        Objects.requireNonNull(changeOrderId, "changeOrderId");
        Objects.requireNonNull(revisionId, "revisionId");
        Objects.requireNonNull(lineId, "lineId");
        requireKey(idempotencyKey);
        commandContext.validate();
        return transactions.inTransaction(tx -> {
            var access = commandContext.changeOrders(tx);
            ChangeOrder aggregate = Objects.requireNonNull(
                    access.findForUpdate(changeOrderId), "Change order not found");
            access.requireCanReview(commandContext.tenantId(), changeOrderId, commandContext.actorId());
            aggregate.assertProposalDecisionAllowed(changeOrderId);
            var store = tx.variationProposals();
            return access.findForUpdate(commandContext.tenantId(), changeOrderId)
                    .onItem().ifNull().failWith(() -> new IllegalStateException("Change order not found"))
                    .onItem().transformToUni(aggregate ->
                            access.requireCanReview(commandContext.tenantId(), changeOrderId, commandContext.actorId())
                                    .onItem().transformToUni(ignored -> {
                                        aggregate.assertProposalDecisionAllowed(changeOrderId);
                                        return store.findCurrent(commandContext.tenantId(), changeOrderId)
                                                .onItem().transformToUni(current -> {
                                                    VariationProposalRevision revision = current.orElseThrow(
                                                            () -> new IllegalStateException("No proposal revision exists"));
                                                    if (!revision.revisionId().equals(revisionId)) {
                                                        throw new IllegalStateException(
                                                                "Decision targets a stale proposal revision");
                                                    }
                                                    VariationProposalLine line = revision.lines().stream()
                                                            .filter(candidate -> candidate.lineId().equals(lineId))
                                                            .findFirst().orElseThrow(() -> new IllegalArgumentException(
                                                                    "Proposal line does not exist in the current revision"));
                                                    VariationLineApproval decision = VariationLineApproval.decide(
                                                            aggregate, revision, line, outcome, approvedAmount, reason);
                                                    return store.recordDecision(commandContext.tenantId(), changeOrderId,
                                                                    decision, commandContext.actorId(), idempotencyKey)
                                                            .onItem().transform(recorded -> {
                                                                if (!recorded) {
                                                                    throw new IllegalStateException(
                                                                            "Decision was not recorded; the command key may have been reused or the proposal changed");
                                                                }
                                                                return decision;
                                                            });
                                                });
                                    }));
        });
    }

    private static void requireKey(String key) {
        if (key == null || key.isBlank() || key.length() > 255) {
            throw new IllegalArgumentException(
                    "A non-blank idempotency key of at most 255 characters is required");
        }
    }
}
