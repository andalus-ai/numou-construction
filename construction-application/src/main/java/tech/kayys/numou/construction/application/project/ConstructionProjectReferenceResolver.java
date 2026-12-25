package tech.kayys.numou.construction.application.project;

import tech.kayys.numou.construction.domain.wbs.WbsNode;
import tech.kayys.numou.project.spi.contract.ProjectReference;
import tech.kayys.numou.project.spi.contract.WorkItemReference;

import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

/**
 * Resolves stable Project SPI references using verified tenant/actor context
 * and an access-enforcing lookup port. No Project domain entity crosses the
 * bounded-context boundary.
 */
public final class ConstructionProjectReferenceResolver {
    private final TrustedProjectExecutionContext executionContext;
    private final TenantScopedProjectAccess projectAccess;

    public ConstructionProjectReferenceResolver(
            TrustedProjectExecutionContext executionContext,
            TenantScopedProjectAccess projectAccess) {
        this.executionContext = Objects.requireNonNull(executionContext);
        this.projectAccess = Objects.requireNonNull(projectAccess);
    }

    public CompletionStage<ProjectReference> resolveProject(UUID projectId) {
        Objects.requireNonNull(projectId, "projectId is required");
        var tenantId = requireContextValue(executionContext.tenantId(), "tenantId");
        var actorId = requireContextValue(executionContext.actorId(), "actorId");

        return projectAccess.findAccessibleProject(tenantId, actorId, projectId)
                .thenApply(optional -> {
                    var snapshot = optional.orElseThrow(() ->
                            new NoSuchElementException("Project not found"));
                    verifyProjectSnapshot(snapshot, tenantId, projectId);
                    return new ProjectReference(tenantId, projectId, snapshot.projectNumber());
                });
    }

    public CompletionStage<WorkItemReference> resolveWorkItem(
            WbsNode node, UUID parentWorkItemId) {
        Objects.requireNonNull(node, "node is required");
        var tenantId = requireContextValue(executionContext.tenantId(), "tenantId");
        var actorId = requireContextValue(executionContext.actorId(), "actorId");
        var typeKey = switch (node.type()) {
            case WORK_PACKAGE -> "construction.work-package";
            case ACTIVITY -> "construction.activity";
            case PROJECT, PHASE -> throw new IllegalArgumentException(
                    "WBS " + node.type() + " nodes are not Project work items");
        };

        return projectAccess.findAccessibleProject(tenantId, actorId, node.projectId())
                .thenCompose(optional -> {
                    var project = optional.orElseThrow(() ->
                            new NoSuchElementException("Project not found"));
                    verifyProjectSnapshot(project, tenantId, node.projectId());

                    if (parentWorkItemId == null) {
                        return CompletableFuture.completedFuture(new WorkItemReference(
                                tenantId, node.projectId(), node.id().value(), typeKey, null));
                    }

                    return projectAccess.findAccessibleWorkItem(
                                    tenantId, actorId, node.projectId(), parentWorkItemId)
                            .thenApply(parentOptional -> {
                                var parent = parentOptional.orElseThrow(() ->
                                        new NoSuchElementException("Parent work item not found"));
                                if (!tenantId.equals(parent.tenantId())
                                        || !node.projectId().equals(parent.projectId())
                                        || !parentWorkItemId.equals(parent.workItemId())) {
                                    throw new SecurityException("Parent work item is outside the verified Project scope");
                                }
                                return new WorkItemReference(
                                        tenantId, node.projectId(), node.id().value(), typeKey, parentWorkItemId);
                            });
                });
    }

    private static void verifyProjectSnapshot(
            TenantScopedProjectAccess.ProjectSnapshot snapshot,
            UUID tenantId,
            UUID projectId) {
        if (!tenantId.equals(snapshot.tenantId()) || !projectId.equals(snapshot.projectId())) {
            throw new SecurityException("Project lookup returned a resource outside the verified tenant scope");
        }
    }

    private static UUID requireContextValue(UUID value, String name) {
        if (value == null) {
            throw new SecurityException("Trusted " + name + " is unavailable");
        }
        return value;
    }
}
