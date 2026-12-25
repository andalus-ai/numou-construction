# Project Integration Boundary

Status: proposed architecture baseline
Canonical ownership contract: [numou-project DOMAIN-AND-CAPABILITY-OWNERSHIP.md](https://github.com/andalus-ai/numou-project/blob/architecture/project-domain-boundaries/docs/architecture/DOMAIN-AND-CAPABILITY-OWNERSHIP.md)

## Construction owns specialist capabilities

Keep the following in `numou-construction`:
- BOQ/BQ, quantity takeoff, measurement sheets and valuation rules.
- Construction work packages and construction-specific WBS extensions.
- Site execution, site diaries, daily reports and field operations.
- Construction contracts, subcontract administration, claims and variations.
- Progress certificates, retention and advance recovery rules.
- Construction QA/QC, inspections, defects, HSE and handover.
- Construction-specific progress and cost-control policies.

## Project Core owns generic capabilities

Consume `numou-project` for:
- Project identity and lifecycle.
- Generic WBS, tasks and work-item lifecycle.
- Generic milestones, dependencies, scheduling and baselines.
- Generic project/program/portfolio relationships.
- Generic risks, issues, resource references and governance contracts.

Construction must not maintain a parallel generic Project or Task aggregate. Construction-specific work packages and WBS nodes should reference or extend Project contracts.

## Dependency and integration rules

1. Construction may depend on published Project contracts; Project must never depend on Construction.
2. Keep construction domain entities and persistence owned by this repository.
3. Do not share database tables or repositories with Project.
4. Carry tenant, correlation and causation identifiers across integration boundaries.
5. Use versioned events for asynchronous integration and explicit ports for synchronous operations.
6. Consumers must be idempotent; event delivery must tolerate retries and duplicates.
7. Integrate Finance, Workforce, Asset, Document, Identity, Notification and Workflow through their owning Numou contracts/adapters. Do not copy their models or services.
8. Preserve construction-specific invariants when mapping to generic project concepts.
9. Do not remove existing classes or migrations until consumers and data migration impacts have been audited.

## Required audit before consolidation

Inventory aggregates, entities, repositories, services, REST resources, events, DTOs, database migrations, Maven dependencies, tests and downstream consumers. Classify each item as:
- KEEP-CONSTRUCTION
- USE-PROJECT-CONTRACT
- REUSE-OTHER-NUMOU-CONTEXT
- DUPLICATE-TO-DEPRECATE
- NEEDS-DECISION

Record source path and evidence for every proposed move or removal.

## Acceptance criteria

- Construction builds and runs without a dependency from Project back to Construction.
- Project Core remains installable without Construction.
- Generic project/task lifecycle is owned once.
- Construction-specific data and migrations remain in Construction.
- Contract, tenant-isolation and idempotency tests cover cross-context integration.
