package tech.kayys.numou.construction.adapter.project;

import org.junit.jupiter.api.Test;
import tech.kayys.numou.construction.domain.wbs.WbsNode;
import tech.kayys.numou.construction.domain.wbs.WbsNodeType;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class ConstructionProjectReferenceFactoryTest {

    private final UUID tenantId = UUID.randomUUID();
    private final UUID projectId = UUID.randomUUID();
    private final VerifiedProjectReferenceContext context =
            new VerifiedProjectReferenceContext(tenantId, projectId, "PRJ-2026-001");

    @Test
    void mapsProjectUsingVerifiedTenantAndProjectSnapshot() {
        var node = node(WbsNodeType.WORK_PACKAGE);

        var reference = ConstructionProjectReferenceFactory.toProjectReference(node, context);

        assertThat(reference.tenantId()).isEqualTo(tenantId);
        assertThat(reference.projectId()).isEqualTo(projectId);
        assertThat(reference.projectNumber()).isEqualTo("PRJ-2026-001");
    }

    @Test
    void mapsOnlyExecutableWbsNodesToNamespacedWorkItemTypes() {
        var workPackage = ConstructionProjectReferenceFactory.toWorkItemReference(
                node(WbsNodeType.WORK_PACKAGE), context, null);
        var activity = ConstructionProjectReferenceFactory.toWorkItemReference(
                node(WbsNodeType.ACTIVITY), context, UUID.randomUUID());

        assertThat(workPackage.typeKey()).isEqualTo("construction.work-package");
        assertThat(activity.typeKey()).isEqualTo("construction.activity");
        assertThat(activity.parentWorkItemId()).isNotNull();
        assertThat(workPackage.tenantId()).isEqualTo(tenantId);
    }

    @Test
    void rejectsWbsNodeFromDifferentProjectContext() {
        var otherProjectNode = WbsNode.create(
                UUID.randomUUID(), null, "1", "Other project", WbsNodeType.WORK_PACKAGE);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> ConstructionProjectReferenceFactory.toProjectReference(
                        otherProjectNode, context))
                .withMessageContaining("does not match");
    }

    @Test
    void rejectsProjectAndPhaseNodesAsWorkItems() {
        for (var type : new WbsNodeType[]{WbsNodeType.PROJECT, WbsNodeType.PHASE}) {
            assertThatIllegalArgumentException()
                    .isThrownBy(() -> ConstructionProjectReferenceFactory.toWorkItemReference(
                            node(type), context, null))
                    .withMessageContaining("are not Project work items");
        }
    }

    @Test
    void rejectsSelfParentReference() {
        var node = node(WbsNodeType.ACTIVITY);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> ConstructionProjectReferenceFactory.toWorkItemReference(
                        node, context, node.id().value()))
                .withMessageContaining("own parent");
    }

    private WbsNode node(WbsNodeType type) {
        return WbsNode.create(projectId, null, "1", "Node", type);
    }
}
