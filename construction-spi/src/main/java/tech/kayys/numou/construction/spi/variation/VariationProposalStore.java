package tech.kayys.numou.construction.spi.variation;

import io.smallrye.mutiny.Uni;
import tech.kayys.numou.construction.domain.variation.VariationLineApproval;
import tech.kayys.numou.construction.domain.variation.VariationProposalRevision;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Tenant-scoped persistence port for immutable variation proposal history.
 *
 * <p>Implementations must execute each write in the caller's command transaction.
 * Revision append is a compare-and-set against the expected current revision id
 * (null means no revision exists); this is the concurrency boundary for revision
 * numbering. Decision writes must verify that the referenced revision is still
 * current and enforce idempotency for the supplied command key.</p>
 *
 * <p>The tenant identifier must come from trusted request/runtime scope. It must
 * never be accepted from a user-controlled command payload.</p>
 */
public interface VariationProposalStore {
    Uni<Optional<VariationProposalRevision>> findCurrent(String tenantId, UUID changeOrderId);

    Uni<List<VariationProposalRevision>> listRevisions(String tenantId, UUID changeOrderId);

    Uni<Boolean> appendRevision(
            String tenantId,
            VariationProposalRevision revision,
            UUID expectedCurrentRevisionId,
            String idempotencyKey);

    Uni<Boolean> recordDecision(
            String tenantId,
            UUID changeOrderId,
            VariationLineApproval decision,
            UUID reviewerId,
            String idempotencyKey);
}
