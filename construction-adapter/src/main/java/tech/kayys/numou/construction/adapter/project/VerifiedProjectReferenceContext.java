package tech.kayys.numou.construction.adapter.project;

import java.util.Objects;
import java.util.UUID;

/**
 * Project metadata resolved by the caller under a trusted tenant context.
 *
 * <p>Do not construct this value from request-body fields. The tenant and
 * project snapshot must come from authenticated tenant context and a
 * tenant-scoped Project lookup.</p>
 */
public record VerifiedProjectReferenceContext(
        UUID tenantId,
        UUID projectId,
        String projectNumber) {

    public VerifiedProjectReferenceContext {
        Objects.requireNonNull(tenantId, "tenantId is required");
        Objects.requireNonNull(projectId, "projectId is required");
        Objects.requireNonNull(projectNumber, "projectNumber is required");
        if (projectNumber.isBlank()) {
            throw new IllegalArgumentException("projectNumber cannot be blank");
        }
        projectNumber = projectNumber.trim();
    }
}
