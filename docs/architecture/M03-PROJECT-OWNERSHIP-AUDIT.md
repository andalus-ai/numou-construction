# M03 — Construction and Project ownership audit

**Status:** source inventory and ownership classification; no destructive migration  
**Related contract:** `numou-project` Project Extension SPI

## Source evidence

The current Construction source contains the following records associated with a project:

| Source model | Observed responsibility | Classification |
|---|---|---|
| `domain/profile/ConstructionProjectProfile` | Construction-specific project profile/type | KEEP-CONSTRUCTION |
| `domain/wbs/WbsNode` | WBS code, parent hierarchy, node type, optional Project task link | KEEP-CONSTRUCTION + USE-PROJECT-CONTRACT |
| `domain/planning/ConstructionPlan` | Construction plan lifecycle | KEEP-CONSTRUCTION |
| `domain/controls/ProjectControlBaseline` | Construction control baseline approval | KEEP-CONSTRUCTION; boundary review with Project scheduling |
| `domain/contract/ConstructionContract` | Construction client/contractor parties, original value and activation | KEEP-CONSTRUCTION pending Finance/commercial boundary |
| `domain/variation/ChangeOrder` | Construction variation/change workflow | KEEP-CONSTRUCTION pending commercial boundary |
| `domain/risk/ConstructionClaim` | Construction claim lifecycle | KEEP-CONSTRUCTION pending Finance/commercial boundary |

The WBS node currently stores `projectId`, `parentNodeId`, a construction node type, and optional `projectTaskId`. It is not a replacement for the generic ProjectTask aggregate: it represents a construction breakdown and may link to an executable Project task.

## Ownership rules

- Project owns generic project identity/lifecycle, phases, milestones, work items/tasks, generic dependencies and reusable planning contracts.
- Construction owns construction WBS classification/codes, BOQ, quantity takeoff, measurement, site plans, field execution, construction quality, HSE, construction contracts/variations and handover.
- A WBS work package/activity may reference a Project work item; it must not copy the ProjectTask lifecycle or become a second generic task system.
- ConstructionPlan and ProjectControlBaseline remain specialist until a detailed comparison proves their semantics are already represented by a stable Project contract.
- Construction contract/change-order/claim models must be compared with Project commercial models and Numou Finance before any consolidation. Similar names alone do not establish duplicate ownership.
- Construction persistence, migrations and specialist events stay in this repository.

## Next safe implementation steps

1. Add the released `numou-project-spi` dependency through the approved Numou BOM/version alignment after artifact publication is verified.
2. Implement an adapter that translates Construction project/work-package identities to tenant-scoped Project references.
3. Define the mapping between WBS node types and Project extension work-item types; only executable node types should map to work items.
4. Keep WBS parent-child relationships and construction coding in Construction.
5. Add integration tests for tenant mismatch, missing Project references, duplicate event delivery and stale references.
6. Resolve the commercial boundary separately with Finance and Project owners.
7. Only then propose migrations/deprecations backed by consumer and schema evidence.

## Prohibited shortcuts

- Do not replace WBS with ProjectTask.
- Do not move BOQ, quantity, progress measurement, site controls or HSE into Project.
- Do not delete construction contract/variation/claim models based on matching class names.
- Do not make Project depend on Construction.
- Do not claim a working runtime extension or event subscription until adapters and outbox/inbox are implemented and tested.
