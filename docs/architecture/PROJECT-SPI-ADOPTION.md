# Project SPI Adoption

Status: M04 adapter declaration implemented; runtime discovery and event integration remain pending.

## Ownership

Construction owns BOQ/BQ, quantity surveying, work packages, site execution, construction contracts, claims, variations, HSE and construction QA/QC. Generic project identity, lifecycle, milestones, generic work-item lifecycle and portfolio remain owned by numou-project.

Construction WBS is not replaced by generic Project work items. WBS codes, parent-child hierarchy, classification and construction-specific controls remain in Construction.

## Dependency and release gate

The Construction adapter consumes `numou-project-spi` from the Project release train:

```xml
<dependency>
    <groupId>tech.kayys.numou</groupId>
    <artifactId>numou-project-spi</artifactId>
    <version>${project.version}</version>
</dependency>
```

This dependency is added to `construction-adapter`, not to the Construction domain. It must resolve from the same Numou release train. The Project SPI implementation is currently proposed in `numou-project` PR #2; merge and publish/install that artifact before expecting the Construction build to resolve it. Do not copy the SPI classes into Construction or create a local duplicate.

## Extension declaration

`ConstructionProjectExtension` declares two specialist work-item types:

- `construction.work-package`: an executable package of site work.
- `construction.activity`: a measurable activity within a work package.

Both advertise only generic Project capabilities: hierarchy, scheduling, progress tracking, assignment and dependencies. Construction-specific attributes, BOQ links, measurements, site records and valuations are deliberately absent from the generic descriptor.

WBS `PROJECT` and `PHASE` nodes are not exported as work-item types. They remain Construction WBS structure and must not become duplicate Project project/phase aggregates.

The declaration is metadata only. It does not claim that the host currently discovers or registers extensions at runtime. Runtime discovery, duplicate type-key rejection and compatibility enforcement must be implemented by the Project host before the declaration is automatically loaded.

## Cross-context references

Use ProjectReference and WorkItemReference at application/integration boundaries. Always propagate tenant identity and verify tenant ownership before resolving a project or work item. Do not persist a Project domain entity inside a Construction aggregate.

The current WBS aggregate stores project and task UUIDs but has no tenant identifier. Therefore this milestone does not manufacture a tenant-scoped ProjectReference from WBS data. A later tenant-context integration must supply trusted tenant identity from the authenticated/application context and validate it at the boundary.

## Events

Consume versioned generic Project lifecycle events where needed. Use event ID for idempotency and preserve tenant, correlation and causation metadata. Publish specialist Construction events from Construction's own bounded context. Event delivery must be backed by transactional outbox/inbox and tested for duplicate delivery before production reliance.

## Implemented in M04

- Project SPI dependency declared in the Construction adapter module.
- Concrete Construction extension metadata declaration.
- Work-package and activity type descriptors with generic capabilities.
- Unit tests for extension identity, exported type keys and capabilities.

## Still pending

- Project SPI PR #2 merge and artifact publication/resolution.
- Host-side runtime extension discovery and duplicate type-key rejection.
- Tenant context propagation and validated project/work-item reference adapter.
- Concrete Project event consumers and Construction event publisher adapters.
- Transactional outbox/inbox integration and end-to-end contract tests.
- Quarkus 4.x / Java build and CI verification after the dependency is available.
