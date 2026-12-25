# Project SPI Adoption

Status: M05 adds a tenant-scoped reference mapping boundary. Runtime extension discovery and event integration remain pending.

## Ownership

Construction owns BOQ/BQ, quantity surveying, work packages, site execution, construction contracts, claims, variations, HSE and construction QA/QC. Generic project identity, lifecycle, milestones, generic work-item lifecycle and portfolio remain owned by numou-project.

Construction WBS is not replaced by generic Project work items. WBS codes, parent-child hierarchy, classification and construction-specific controls remain in Construction.

## Dependency and release gate

The Construction adapter consumes the published `numou-project-spi` contract from the Project release train. The dependency is added to `construction-adapter`, not to the Construction domain. Do not copy SPI classes into Construction or create local duplicates.

## Extension declaration

`ConstructionProjectExtension` declares two specialist work-item types:

- `construction.work-package`: an executable package of site work.
- `construction.activity`: a measurable activity within a work package.

Both advertise only generic Project capabilities: hierarchy, scheduling, progress tracking, assignment and dependencies. Construction-specific attributes, BOQ links, measurements, site records and valuations remain outside the generic descriptor.

WBS `PROJECT` and `PHASE` nodes are not exported as work-item types. They remain Construction WBS structure and must not become duplicate Project project/phase aggregates.

The declaration is metadata only. It does not claim that the host currently discovers or registers extensions at runtime. Runtime discovery, duplicate type-key rejection and compatibility enforcement must be implemented by the Project host before the declaration is automatically loaded.

## Tenant-safe references (M05)

`ConstructionProjectReferenceFactory` maps a Construction WBS node to the neutral Project SPI references. Its required `VerifiedProjectReferenceContext` contains tenant ID, Project ID and Project number.

The context is a trusted boundary value: callers must obtain tenant identity from authenticated server-side tenant context and resolve the Project under that tenant before constructing it. Never populate it directly from request-body fields or an unvalidated tenant header.

The factory verifies that the WBS node's project ID matches the verified Project context. It maps only `WORK_PACKAGE` and `ACTIVITY` to `construction.work-package` and `construction.activity`. `PROJECT` and `PHASE` remain WBS-only structures. A parent work-item ID is accepted only when the caller has independently resolved the correct generic work-item parent; the factory deliberately does not assume that every WBS parent is a Project work item.

The mapping is structural. It does not query Project, prove that a Project/work item still exists, or establish authorization. The application boundary must perform tenant-scoped lookup and authorization before calling the factory. Project SPI tenant IDs are UUIDs; callers must use the canonical tenant UUID from the trusted identity provider and must not silently convert arbitrary tenant strings.

The WBS aggregate remains free of tenant persistence. Tenant identity is supplied at the application/integration boundary, not inferred from WBS state.

## Events

Consume versioned generic Project lifecycle events where needed. Use event ID for idempotency and preserve tenant, correlation and causation metadata. Publish specialist Construction events from Construction's own bounded context. Event delivery must be backed by transactional outbox/inbox and tested for duplicate delivery before production reliance.

## Implemented

- M04: Project SPI dependency and Construction extension metadata declaration.
- M05: verified Project context DTO, WBS-to-Project reference factory, explicit work-item type mapping, project consistency checks and unit contract tests.

## Still pending

- Host-side runtime extension discovery and duplicate type-key rejection.
- Tenant-context binding to the production authentication/tenant resolver.
- Tenant-scoped Project/work-item lookup and authorization adapter; stale-reference behavior.
- Concrete Project event consumers and Construction event publisher adapters.
- Transactional outbox/inbox integration and end-to-end contract tests.
- Quarkus 4.x / Java build and CI verification for this branch.
