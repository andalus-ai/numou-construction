package tech.kayys.numou.construction.application.project;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletionStage;

/**
 * Application port for Project/work-item lookup under tenant and actor scope.
 *
 * <p>Implementations must enforce tenant isolation and resource authorization
 * in the same lookup boundary. Cross-tenant resources must be indistinguishable
 * from absent resources. This is not an adapter to the unscoped ProjectRepository
 * unless the runtime persistence adapter independently enforces tenant context.</p>
 */
public interface TenantScopedProjectAccess {

    CompletionStage<Optional<ProjectSnapshot>> findAccessibleProject(
            UUID tenantId, UUID actorId, UUID projectId);

    CompletionStage<Optional<WorkItemSnapshot>> findAccessibleWorkItem(
            UUID tenantId, UUID actorId, UUID projectId, UUID workItemId);

    record ProjectSnapshot(UUID tenantId, UUID projectId, String projectNumber) {
        public ProjectSnapshot {
            if (tenantId == null || projectId == null || projectNumber == null || projectNumber.isBlank()) {
                throw new IllegalArgumentException("Complete Project snapshot is required");
            }
            projectNumber = projectNumber.trim();
        }
    }

    record WorkItemSnapshot(UUID tenantId, UUID projectId, UUID workItemId) {
        public WorkItemSnapshot {
            if (tenantId == null || projectId == null || workItemId == null) {
                throw new IllegalArgumentException("Complete work-item snapshot is required");
            }
        }
    }
}
