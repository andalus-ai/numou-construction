# Project SPI Adoption

Status: M06 adds the application-level tenant-scoped reference resolution contract. Production identity and persistence adapters remain an explicit integration gate.

## Ownership

Construction owns BOQ/BQ, quantity surveying, work packages, site execution, construction contracts, claims, variations, HSE and construction QA/QC. Generic project identity, lifecycle, milestones, generic work-item lifecycle and portfolio remain owned by numou-project.

Construction WBS is not replaced by generic Project work items. WBS codes, parent-child hierarchy, classification and construction-specific controls remain in Construction.

## Dependency and release gate

The Project SPI dependency is used by Construction application and adapter modules. Do not copy SPI classes into Construction or create local duplicates. The Project SPI artifact must be available from the same Numou release train before a clean Maven build can resolve it.

## Extension declaration

`ConstructionProjectExtension` declares two specialist work-item types:

- `construction.work-package`: an executable package of site work.
- `construction.activity`: a measurable activity within a work package.

Both advertise only generic Project capabilities: hierarchy, scheduling, progress tracking, assignment and dependencies. Construction-specific attributes, BOQ links, measurements, site records and valuations remain outside the generic descriptor.

WBS `PROJECT` and `PHASE` nodes are not exported as work-item types. They remain Construction WBS structure and must not become duplicate Project project/phase aggregates.

The declaration is metadata only. It does not claim that the host currently discovers or registers extensions at runtime. Runtime discovery, duplicate type-key rejection and compatibility enforcement must be implemented by the Project host before the declaration is automatically loaded.

## Tenant-safe references (M05)

M05 introduced a verified Project context and structural WBS-to-Project reference mapping. The WBS aggregate remains free of tenant persistence. Tenant identity is supplied at the application/integration boundary, never inferred from WBS state.

## Application resolution boundary (M06)

The application module now defines:

- `TrustedProjectExecutionContext`: supplies canonical tenant UUID and actor UUID from verified server-side runtime context.
- `TenantScopedProjectAccess`: resolves a Project and optional parent work item under both tenant and actor scope.
- `ConstructionProjectReferenceResolver`: creates neutral Project SPI references only after those access checks succeed.

The access port must return an empty result for both unknown and cross-tenant/inaccessible resources, avoiding cross-tenant existence disclosure. Returned snapshots are checked again against the requested tenant and Project. Parent work items must belong to the same tenant and Project. Only executable WBS types map to Project work-item references.

**No production adapter is supplied yet.** The current Project `ProjectRepository` lookup contract is not tenant-scoped; its own documentation leaves tenant scoping to runtime adapters. The existing Construction consultancy tenant context uses a string tenant identifier, while Project SPI references use UUID. These are not silently converted or treated as interchangeable. A host adapter must bridge the canonical Numou identity context to UUID only after the canonical tenant identifier contract is confirmed, and must enforce tenant isolation in the same transaction/database context as Project reads. Do not implement this port by directly calling an unscoped repository without a proven tenant/RLS boundary.

M06 therefore supplies an enforceable application contract and unit tests, not a claim of production tenant isolation. Until the identity and persistence adapters are wired and integration-tested, this resolver must not be exposed as a production-ready endpoint.

## Events

Consume versioned generic Project lifecycle events where needed. Use event ID for idempotency and preserve tenant, correlation and causation metadata. Publish specialist Construction events from Construction's own bounded context. Event delivery must be backed by transactional outbox/inbox and tested for duplicate delivery before production reliance.

## Implemented

- M04: Project SPI dependency and Construction extension metadata declaration.
- M05: verified Project context DTO, WBS-to-Project reference mapping and structural tests.
- M06: tenant/actor-scoped application access port, trusted execution-context port, reference resolver and unit tests for inaccessible resources, scope mismatch and parent validation.

## Still pending

- Canonical tenant UUID mapping from Numou identity/tenant context; reconcile existing string tenant contexts.
- Production implementation of `TrustedProjectExecutionContext`.
- Production `TenantScopedProjectAccess` adapter with tenant isolation and resource authorization.
- Project-side tenant-scoped query contract or documented runtime persistence/RLS enforcement; do not use unscoped `ProjectRepository` as a substitute.
- Stale-reference handling and end-to-end tests using the real tenant-aware database role and transaction connection.
- Host-side runtime extension discovery and duplicate type-key rejection.
- Concrete Project event consumers, Construction event publisher, transactional outbox/inbox.
- Quarkus 4.x / Java build and CI verification for this branch.
