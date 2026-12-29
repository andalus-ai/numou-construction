package tech.kayys.numou.construction.spi.idempotency;

import io.smallrye.mutiny.Uni;
import tech.kayys.numou.construction.domain.consultancy.ConsultancyEngagement;
import tech.kayys.numou.construction.domain.consultancy.ConsultancyEngagementId;
import tech.kayys.numou.construction.domain.consultancy.ConsultancyDeliverable;
import tech.kayys.numou.construction.domain.consultancy.ConsultancyDeliverableId;
import tech.kayys.numou.construction.domain.consultancy.ConsultancyDeliverableHistoryEntry;
import tech.kayys.numou.construction.domain.boq.BoqCalculationPolicy;
import tech.kayys.numou.construction.domain.boq.BoqRevisionSnapshot;
import tech.kayys.numou.construction.domain.contract.ContractValue;
import tech.kayys.numou.construction.domain.contract.ConstructionContract;
import tech.kayys.numou.construction.domain.variation.ChangeOrder;
import tech.kayys.numou.construction.domain.variation.ChangeOrderItem;
import tech.kayys.numou.construction.domain.variation.ContractVariationValuationSnapshot;
import tech.kayys.numou.construction.spi.outbox.TransactionalOutboxEvent;
import tech.kayys.numou.construction.spi.variation.VariationProposalStore;
import tech.kayys.numou.construction.spi.variation.ChangeOrderCommandAccess;

import java.time.Instant;
import java.util.Optional;
import java.util.List;
import java.util.UUID;

/**
 * Transaction-scoped capabilities for one command execution.
 *
 * <p>Every method must use the same database connection/transaction. Implementations
 * must not delegate to pool-level methods that acquire independent connections.</p>
 */
public interface TransactionalCommandContext {
    Uni<CommandIdempotencyStore.ReservationResult> reserve(
            CommandIdempotencyStore.Reservation reservation);

    Uni<Boolean> complete(String tenantId, String key, String requestFingerprint,
                          String responseJson, Instant completedAt);

    Uni<Optional<CommandIdempotencyStore.StoredOutcome>> find(String tenantId, String key);

    /** Inserts an event through this context's transaction-bound connection. */
    Uni<Void> appendOutboxEvent(TransactionalOutboxEvent event);

    BoqRevisionOperations boqRevisions();

    /** Tenant-scoped variation proposal persistence bound to this command transaction. */
    VariationProposalStore variationProposals();

    /** Transaction-bound ChangeOrder loading and authorization; default fails closed. */
    default ChangeOrderCommandAccess changeOrders() {
        throw new UnsupportedOperationException(
                "Transaction-bound ChangeOrder access is not implemented by this adapter");
    }

    /**
     * ChangeOrder aggregate loading and authorization bound to this transaction.
     * The default fails closed until an adapter supplies a transaction-aware implementation.
     */
    default ChangeOrderCommandAccess changeOrders() {
        throw new UnsupportedOperationException(
                "Transaction-bound ChangeOrder access is not implemented by this adapter");
    }

    /**
     * Transaction-bound consultancy writes. Adapters must use this context's
     * connection so the aggregate save and idempotency outcome commit atomically.
     * The default deliberately fails closed for adapters not yet upgraded.
     */
    default ConsultancyOperations consultancy() {
        throw new UnsupportedOperationException(
                "Transactional consultancy operations are not implemented by this adapter");
    }

    /**
     * Transaction-bound variation ledger primitives. This is deliberately not a
     * complete aggregate workflow: callers must load/authorize aggregates and
     * append the outbox event in this same command transaction.
     */
    default VariationApplicationOperations variationApplications() {
        throw new UnsupportedOperationException(
                "Transactional variation application operations are not implemented by this adapter");
    }

    interface VariationApplicationOperations {
        Uni<Void> initializeBalance(String tenantId, UUID projectId, UUID contractId,
                                    ContractValue originalValue);
        Uni<Void> appendAppliedValuation(String tenantId, UUID projectId, UUID contractId,
                                         UUID actorId, long expectedContractRevision,
                                         ContractVariationValuationSnapshot snapshot);
    }

    /**
     * Transaction-bound canonical construction aggregate access. Implementations
     * must use the command transaction's connection and tenant-scope every operation.
     */
    default VariationAggregateOperations variationAggregates() {
        throw new UnsupportedOperationException(
                "Transactional construction variation aggregate access is not implemented by this adapter");
    }

    interface VariationAggregateOperations {
        Uni<Optional<Versioned<ConstructionContract>>> loadContractForUpdate(
                String tenantId, UUID projectId, UUID contractId);
        Uni<Void> insertContract(String tenantId, ConstructionContract contract);
        Uni<Boolean> updateContractStatus(String tenantId, UUID projectId, UUID contractId,
                                          long expectedRevision, ConstructionContract contract);

        Uni<Optional<Versioned<ChangeOrder>>> loadChangeOrderForUpdate(
                String tenantId, UUID projectId, UUID contractId, UUID changeOrderId);
        Uni<Void> insertChangeOrder(String tenantId, ChangeOrder changeOrder);
        Uni<Boolean> updateChangeOrderState(String tenantId, UUID projectId, UUID contractId,
                                            long expectedRevision, ChangeOrder changeOrder);

        Uni<List<ChangeOrderItem>> loadItemsForUpdate(
                String tenantId, UUID projectId, UUID contractId, UUID changeOrderId);
        Uni<Void> insertItem(String tenantId, UUID projectId, UUID contractId,
                             UUID changeOrderId, ChangeOrderItem item);
    }

    record Versioned<T>(T aggregate, long revision) {
        public Versioned {
            java.util.Objects.requireNonNull(aggregate, "aggregate");
            if (revision < 0) throw new IllegalArgumentException("Aggregate revision cannot be negative");
        }
    }

    interface ConsultancyOperations {
        Uni<ConsultancyEngagement> saveEngagement(String tenantId, ConsultancyEngagement engagement);
        Uni<Optional<ConsultancyEngagement>> findEngagement(
                String tenantId, ConsultancyEngagementId engagementId);

        /** Fails closed for adapters that have not implemented deliverable persistence yet. */
        default Uni<ConsultancyDeliverable> saveDeliverable(
                String tenantId, ConsultancyDeliverable deliverable) {
            return Uni.createFrom().failure(new UnsupportedOperationException(
                    "Transactional consultancy deliverable inserts are not implemented by this adapter"));
        }

        /** Fails closed for adapters that have not implemented deliverable persistence yet. */
        default Uni<Optional<ConsultancyDeliverable>> findDeliverable(
                String tenantId, ConsultancyDeliverableId deliverableId) {
            return Uni.createFrom().failure(new UnsupportedOperationException(
                    "Transactional consultancy deliverable lookups are not implemented by this adapter"));
        }

        /** Updates a deliverable using a tenant-scoped lifecycle compare-and-set. */
        default Uni<ConsultancyDeliverable> updateDeliverable(
                String tenantId, ConsultancyDeliverable deliverable) {
            return Uni.createFrom().failure(new UnsupportedOperationException(
                    "Transactional consultancy deliverable updates are not implemented by this adapter"));
        }

        /** Appends an immutable snapshot through the same transaction-bound connection. */
        default Uni<Void> appendDeliverableHistory(String tenantId, ConsultancyDeliverableHistoryEntry entry) {
            return Uni.createFrom().failure(new UnsupportedOperationException(
                    "Transactional consultancy deliverable history is not implemented by this adapter"));
        }

        /** Lists a tenant-scoped immutable deliverable timeline in append order. */
        default Uni<List<ConsultancyDeliverableHistoryEntry>> listDeliverableHistory(
                String tenantId, ConsultancyDeliverableId deliverableId) {
            return Uni.createFrom().failure(new UnsupportedOperationException(
                    "Transactional consultancy deliverable history queries are not implemented by this adapter"));
        }

        /** Updates an existing tenant-scoped engagement in the same command transaction. */
        default Uni<ConsultancyEngagement> updateEngagement(String tenantId, ConsultancyEngagement engagement) {
            return Uni.createFrom().failure(new UnsupportedOperationException(
                    "Transactional consultancy engagement updates are not implemented by this adapter"));
        }
    }

    /** Transaction-bound BOQ operations; adapter must use this context's connection. */
    interface BoqRevisionOperations {
        Uni<BoqRevisionSnapshot> captureDraft(String tenantId, UUID boqId, UUID actorId,
                                               BoqCalculationPolicy policy, Instant now);
        Uni<BoqRevisionSnapshot> submitForReview(String tenantId, UUID boqId, int revisionNumber,
                                                  UUID actorId, Instant now);
        Uni<BoqRevisionSnapshot> approve(String tenantId, UUID boqId, int revisionNumber,
                                         UUID actorId, Instant now);
    }
}
