# M03 — Construction ownership and Project integration audit

Date: 2026-12-25
Status: audited proposal; no source or schema moves authorized.

## Construction capabilities already present

The repository has domain/application/SPI/adapter boundaries and visible capability areas including:
- BOQ and revision snapshots.
- Construction contract and parties.
- Variations/change orders.
- Payment certificates.
- Cost entries and project controls/baselines/earned value.
- Progress measurement, construction WBS and site execution.
- HSE, quality, equipment, material procurement, labor requirements and field reporting.
- Drawings, RFIs, site instructions and handover/closeout.
- Consultancy engagement/deliverables and evidence lifecycle.
- PostgreSQL adapters for BOQ revision, consultancy evidence, idempotency, tenant transaction context and outbox.

## Consolidation with Numou Project

Construction owns construction-specific commercial and execution semantics. Project remains the generic lifecycle, portfolio and work-management foundation.

| Concern | Construction responsibility | Project responsibility |
|---|---|---|
| Project identity/lifecycle | Reference Project ID; no duplicate lifecycle | Canonical project identity and lifecycle |
| WBS | Construction-specific WBS and quantity/cost/site semantics | Generic work breakdown/work hierarchy only |
| Contract | ConstructionContract and construction terms | Generic project link/projection only |
| Change order | Construction variation, valuation and approval | Generic change request/governance only |
| Claims and payment applications | Construction claim, measured work and certification | Generic project progress projection only |
| Advances and retention | Construction contractual calculations and lifecycle | No construction-specific aggregate |
| BOQ and measurement | Full domain ownership | No BOQ domain model |
| Cost control | Construction estimates, commitments, actual-cost classification and earned-value calculations | Consume Finance/project projections; no accounting ledger |
| Risk and issues | Construction-specific risk controls and site safety hazards | Generic risk/issue governance only |
| People/equipment/material | Construction requirements and allocations | Consume canonical Workforce/Asset/Procurement capabilities where available |

## High-priority design improvements

1. **Project identity contract:** Construction aggregates currently use raw UUID project IDs in places, while Project uses `ProjectId`. Introduce a single canonical integration identifier mapping at the boundary; do not change persisted IDs until migrations are designed.
2. **Contract lifecycle:** add explicit guards for close/suspend/terminate/complete and emit domain events for every material transition. The inspected `ConstructionContract.close()` directly sets CLOSED without a visible guard/event.
3. **Change-order lifecycle:** make submission, review, approval, rejection, withdrawal and application distinct and guarded. Keep approved-but-not-applied separate from applied. Validate valuation, schedule impact and affected BOQ revision as construction-owned facts.
4. **Payment certificate:** distinguish draft, submitted, assessed, certified, disputed, superseded and paid. Certification is evidence/entitlement, not proof of cash settlement; Finance owns payment and ledger truth.
5. **BOQ revision integrity:** maintain immutable approved snapshots, deterministic totals/rounding, revision numbering concurrency, approval authorization and traceable deltas.
6. **Cost control:** distinguish estimate, budget, commitment, accrual, actual cost and forecast-at-completion. Avoid treating all costs as interchangeable transaction entries. Finance owns posted actuals and ledger.
7. **Evidence chain:** link measurements, certificates, BOQ revisions, drawings, RFIs, site instructions and quality/HSE evidence through immutable references and versioned evidence history.
8. **Tenant and idempotency:** preserve trusted tenant context, unique idempotency keys, transactional outbox and concurrency controls for all financial/commercial transitions.
9. **Module boundaries:** organize by bounded capability, not one large construction service. Keep domain independent of Quarkus, SQL and broker adapters.
10. **Optional Project integration:** a Construction-only profile must not require a live Project deployment; integration should be adapter-driven and use public contracts.

## Required next implementation order

A. Harden Project integration identifiers and public contract compatibility.
B. Harden Construction contract and change-order state machines with domain tests.
C. Strengthen payment certificate lifecycle and Finance handoff.
D. Review BOQ revision invariants, concurrency and deterministic calculations.
E. Reconcile cost-control vocabulary with Finance and define read-model boundaries.
F. Add contract tests and independent Maven consumer/build verification.

## Build/release concern

The inspected Construction root POM uses `numou-parent:0.1.0-SNAPSHOT` with `relativePath` disabled. Project uses `numou-framework:0.1.0-SNAPSHOT` with a sibling relative path. Verify both parent artifacts are available to clean CI/consumer builds and align them with the canonical Numou build strategy without changing coordinates blindly.

No source, schema or event was moved/deleted in this audit. Maven tests were not executed.
