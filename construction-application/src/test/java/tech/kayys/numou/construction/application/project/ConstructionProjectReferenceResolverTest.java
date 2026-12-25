package tech.kayys.numou.construction.application.project;

import org.junit.jupiter.api.Test;
import tech.kayys.numou.construction.domain.wbs.WbsNode;
import tech.kayys.numou.construction.domain.wbs.WbsNodeType;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ConstructionProjectReferenceResolverTest {
    private final UUID tenantId = UUID.randomUUID();
    private final UUID actorId = UUID.randomUUID();
    private final UUID projectId = UUID.randomUUID();

    @Test
    void resolvesProjectUsingTrustedTenantAndActorContext() {
        var access = new FakeAccess();
        var resolver = resolver(access);

        var reference = resolver.resolveProject(projectId).toCompletableFuture().join();

        assertThat(reference.tenantId()).isEqualTo(tenantId);
        assertThat(reference.projectId()).isEqualTo(projectId);
        assertThat(reference.projectNumber()).isEqualTo("PRJ-001");
        assertThat(access.lastTenantId).isEqualTo(tenantId);
        assertThat(access.lastActorId).isEqualTo(actorId);
    }

    @Test
    void failsClosedWhenProjectIsNotAccessible() {
        var access = new FakeAccess();
        access.project = Optional.empty();

        assertThatThrownBy(() -> resolver(access).resolveProject(projectId)
                .toCompletableFuture().join())
                .hasRootCauseInstanceOf(java.util.NoSuchElementException.class);
    }

    @Test
    void rejectsProjectLookupResultFromDifferentTenant() {
        var access = new FakeAccess();
        access.project = Optional.of(new TenantScopedProjectAccess.ProjectSnapshot(
                UUID.randomUUID(), projectId, "PRJ-001"));

        assertThatThrownBy(() -> resolver(access).resolveProject(projectId)
                .toCompletableFuture().join())
                .hasRootCauseInstanceOf(SecurityException.class);
    }

    @Test
    void resolvesWorkItemOnlyAfterProjectAndParentAreAccessibleInSameScope() {
        var access = new FakeAccess();
        var parentId = UUID.randomUUID();
        access.parent = Optional.of(new TenantScopedProjectAccess.WorkItemSnapshot(
                tenantId, projectId, parentId));
        var node = WbsNode.create(projectId, null, "1", "Package", WbsNodeType.WORK_PACKAGE);

        var reference = resolver(access).resolveWorkItem(node, parentId).toCompletableFuture().join();

        assertThat(reference.tenantId()).isEqualTo(tenantId);
        assertThat(reference.projectId()).isEqualTo(projectId);
        assertThat(reference.typeKey()).isEqualTo("construction.work-package");
        assertThat(reference.parentWorkItemId()).isEqualTo(parentId);
    }

    @Test
    void rejectsParentFromDifferentProjectOrTenant() {
        var access = new FakeAccess();
        var parentId = UUID.randomUUID();
        access.parent = Optional.of(new TenantScopedProjectAccess.WorkItemSnapshot(
                UUID.randomUUID(), projectId, parentId));
        var node = WbsNode.create(projectId, null, "1", "Activity", WbsNodeType.ACTIVITY);

        assertThatThrownBy(() -> resolver(access).resolveWorkItem(node, parentId)
                .toCompletableFuture().join())
                .hasRootCauseInstanceOf(SecurityException.class);
    }

    @Test
    void rejectsProjectAndPhaseWbsNodesAsWorkItems() {
        var resolver = resolver(new FakeAccess());
        for (var type : new WbsNodeType[]{WbsNodeType.PROJECT, WbsNodeType.PHASE}) {
            var node = WbsNode.create(projectId, null, "1", "Node", type);
            assertThatThrownBy(() -> resolver.resolveWorkItem(node, null))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    private ConstructionProjectReferenceResolver resolver(FakeAccess access) {
        return new ConstructionProjectReferenceResolver(
                new TrustedProjectExecutionContext() {
                    public UUID tenantId() { return tenantId; }
                    public UUID actorId() { return actorId; }
                }, access);
    }

    private final class FakeAccess implements TenantScopedProjectAccess {
        private Optional<ProjectSnapshot> project =
                Optional.of(new ProjectSnapshot(tenantId, projectId, "PRJ-001"));
        private Optional<WorkItemSnapshot> parent = Optional.empty();
        private UUID lastTenantId;
        private UUID lastActorId;

        public CompletableFuture<Optional<ProjectSnapshot>> findAccessibleProject(
                UUID tenant, UUID actor, UUID project) {
            lastTenantId = tenant;
            lastActorId = actor;
            return CompletableFuture.completedFuture(this.project);
        }

        public CompletableFuture<Optional<WorkItemSnapshot>> findAccessibleWorkItem(
                UUID tenant, UUID actor, UUID project, UUID workItem) {
            lastTenantId = tenant;
            lastActorId = actor;
            return CompletableFuture.completedFuture(parent);
        }
    }
}
