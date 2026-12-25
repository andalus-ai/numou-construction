package tech.kayys.numou.construction.spi.variation;

import tech.kayys.numou.construction.domain.variation.ContractVariationValuationSnapshot;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.CompletionStage;

/**
 * Atomic application boundary for an approved construction variation.
 *
 * <p>Implementations must perform all reads and writes using one tenant-scoped
 * transaction: lock/compare the current contract and variation, verify project
 * ownership and eligible contract status, require APPROVED status, calculate
 * the next valuation from the current effective contract value and priced
 * variation items, persist the immutable snapshot, transition the variation
 * exactly once, update the effective contract value with concurrency protection,
 * and append the domain event to the transactional outbox.</p>
 *
 * <p>Reject repeated application, stale revision, mismatched project/contract,
 * unpriced items, currency mismatch, and contract states other than ACTIVE.
 * A successful return means the database transaction committed; broker delivery
 * is handled separately by the outbox relay. Do not create Finance postings or
 * Budget allocations here.</p>
 *
 * <p>Tenant and actor identifiers come from trusted server-side context, never
 * from an untrusted command payload.</p>
 */
@FunctionalInterface
public interface ChangeOrderApplicationWorkflow {
    CompletionStage<ContractVariationValuationSnapshot> apply(
            String tenantId, UUID projectId, UUID changeOrderId, UUID actorId, Instant appliedAt);
}