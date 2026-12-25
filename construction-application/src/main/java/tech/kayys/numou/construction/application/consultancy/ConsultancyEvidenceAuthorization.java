package tech.kayys.numou.construction.application.consultancy;

import io.smallrye.mutiny.Uni;

import java.util.Objects;
import java.util.UUID;

/**
 * Separate authorization boundary for attaching or reading document evidence.
 *
 * <p>For ATTACH_EVIDENCE, implementations must verify the persisted tenant,
 * actor/organization membership, exact current deliverable revision, DRAFT
 * lifecycle state, and the durable operation/fencing identity. The check must
 * participate in the Construction evidence-freeze protocol in ADR-0002; a
 * detached read followed by a Document write is not sufficient to prevent a
 * submission race. Document access is checked independently because a UUID is
 * a reference, never proof of access.</p>
 */
public interface ConsultancyEvidenceAuthorization {
    Uni<Void> requireDeliverableAccess(DeliverableAccess request);

    Uni<Void> requireDocumentAccess(DocumentAccess request);

    record DeliverableAccess(
            String tenantId, UUID actorId, UUID organizationId, UUID deliverableId, int deliverableRevision, Action action) {
        public DeliverableAccess {
            tenantId = requireTenant(tenantId);
            Objects.requireNonNull(actorId, "Actor id is required");
            Objects.requireNonNull(organizationId, "Organization id is required");
            Objects.requireNonNull(deliverableId, "Deliverable id is required");
            if (deliverableRevision < 1) throw new IllegalArgumentException("Deliverable revision must be positive");
            Objects.requireNonNull(action, "Action is required");
        }
    }

    record DocumentAccess(
            String tenantId, UUID actorId, UUID organizationId, UUID documentId,
            UUID documentVersionId, Action action) {
        public DocumentAccess {
            tenantId = requireTenant(tenantId);
            Objects.requireNonNull(actorId, "Actor id is required");
            Objects.requireNonNull(organizationId, "Organization id is required");
            Objects.requireNonNull(documentId, "Document id is required");
            Objects.requireNonNull(documentVersionId, "Document version id is required");
            Objects.requireNonNull(action, "Action is required");
        }
    }

    enum Action { ATTACH_EVIDENCE, VIEW_EVIDENCE }

    private static String requireTenant(String tenantId) {
        if (tenantId == null || tenantId.isBlank()) {
            throw new IllegalArgumentException("Tenant id is required");
        }
        return tenantId.trim();
    }
}
