package tech.kayys.numou.construction.adapter.project;

import tech.kayys.numou.construction.domain.wbs.WbsNode;
import tech.kayys.numou.construction.domain.wbs.WbsNodeType;
import tech.kayys.numou.project.spi.contract.ProjectReference;
import tech.kayys.numou.project.spi.contract.WorkItemReference;

import java.util.Objects;
import java.util.UUID;

/**
 * Maps Construction-owned WBS nodes to neutral Project SPI references.
 *
 * <p>This factory performs structural mapping only. The caller must first
 * resolve {@link VerifiedProjectReferenceContext} using the trusted tenant
 * context and a tenant-scoped Project lookup. It does not perform I/O or
 * claim that the referenced Project/work item still exists.</p>
 */
public final class ConstructionProjectReferenceFactory {

    public static final String WORK_PACKAGE_TYPE = "construction.work-package";
    public static final String ACTIVITY_TYPE = "construction.activity";

    private ConstructionProjectReferenceFactory() {
    }

    public static ProjectReference toProjectReference(
            WbsNode node,
            VerifiedProjectReferenceContext context) {
        Objects.requireNonNull(node, "node is required");
        Objects.requireNonNull(context, "verified project context is required");
        requireSameProject(node, context);
        return new ProjectReference(context.tenantId(), context.projectId(), context.projectNumber());
    }

    public static WorkItemReference toWorkItemReference(
            WbsNode node,
            VerifiedProjectReferenceContext context,
            UUID parentWorkItemId) {
        Objects.requireNonNull(node, "node is required");
        Objects.requireNonNull(context, "verified project context is required");
        requireSameProject(node, context);

        String typeKey = switch (node.type()) {
            case WORK_PACKAGE -> WORK_PACKAGE_TYPE;
            case ACTIVITY -> ACTIVITY_TYPE;
            case PROJECT, PHASE -> throw new IllegalArgumentException(
                    "WBS " + node.type() + " nodes are not Project work items");
        };

        return new WorkItemReference(
                context.tenantId(),
                context.projectId(),
                node.id().value(),
                typeKey,
                parentWorkItemId);
    }

    private static void requireSameProject(
            WbsNode node,
            VerifiedProjectReferenceContext context) {
        if (!node.projectId().equals(context.projectId())) {
            throw new IllegalArgumentException(
                    "WBS node project does not match the verified Project context");
        }
    }
}
