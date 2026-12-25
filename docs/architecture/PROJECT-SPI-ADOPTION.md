# Project SPI Adoption

Status: M02 consumer guidance

## Ownership

Construction owns BOQ/BQ, quantity surveying, work packages, site execution, construction contracts, claims, variations, HSE and construction QA/QC. Generic project identity, lifecycle, WBS/task lifecycle, milestones, dependencies and portfolio remain owned by numou-project.

## Dependency

Consume the released numou-project-spi artifact through the Numou dependency/BOM policy. Do not pin an arbitrary Project version or introduce a dependency from Project back to Construction.

~~~xml
<dependency>
    <groupId>tech.kayys.numou</groupId>
    <artifactId>numou-project-spi</artifactId>
    <version>${numou.project.version}</version>
</dependency>
~~~

The property above is illustrative; use the version property/BOM published by the selected Numou release train.

## Extension declaration

Implement tech.kayys.numou.project.spi.extension.ProjectExtension in a Construction adapter module. Example:

~~~java
public final class ConstructionProjectExtension implements ProjectExtension {
    @Override
    public ProjectExtensionDescriptor descriptor() {
        return new ProjectExtensionDescriptor(
                "numou-construction", "Numou Construction", "1.0.0");
    }

    @Override
    public Collection<WorkItemTypeDescriptor> workItemTypes() {
        return List.of(new WorkItemTypeDescriptor(
                "construction.work-package",
                "Construction Work Package",
                "Construction-owned package of site execution work",
                Set.of(
                        WorkItemCapability.HIERARCHY,
                        WorkItemCapability.SCHEDULING,
                        WorkItemCapability.PROGRESS_TRACKING,
                        WorkItemCapability.ASSIGNMENT,
                        WorkItemCapability.DEPENDENCIES)));
    }
}
~~~

The extension descriptor is registration metadata only. Construction remains authoritative for work-package details, BOQ/BQ links, measurements, site records, valuations and specialist state.

## Cross-context references

Use ProjectReference and WorkItemReference at application/integration boundaries. Always propagate the tenant identifier and verify tenant ownership before resolving a project or work item. Do not persist a Project domain entity inside a Construction aggregate.

## Events

Consume versioned generic Project lifecycle events where needed. Use event ID for idempotency and preserve tenant, correlation and causation metadata. Publish specialist Construction events from Construction's own bounded context. Event delivery must be backed by an outbox/inbox implementation before production reliance.

## Not yet implemented by this guide

- Runtime extension discovery and duplicate type-key rejection.
- Concrete Construction-to-Project event adapters.
- Project SPI dependency wiring in the Construction Maven reactor.
- Outbox/inbox runtime implementation and contract integration tests.

These require source inventory and release-version alignment before code wiring.
