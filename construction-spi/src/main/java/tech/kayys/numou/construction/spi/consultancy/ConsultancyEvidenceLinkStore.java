package tech.kayys.numou.construction.spi.consultancy;

import io.smallrye.mutiny.Uni;

import java.util.List;
import java.util.UUID;

/**
 * Port for referencing immutable document evidence from consultancy deliverable revisions.
 * Document owns link persistence; Construction supplies the exact revision after authorization.
 */
public interface ConsultancyEvidenceLinkStore {
    Uni<ConsultancyEvidenceLink> attach(
            String tenantId,
            UUID deliverableId,
            int deliverableRevision,
            UUID documentId,
            UUID documentVersionId,
            String relationship,
            UUID actorId);

    Uni<List<ConsultancyEvidenceLink>> findByDeliverable(String tenantId, UUID deliverableId);
}
