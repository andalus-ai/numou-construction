# Construction Variation and Budget Ownership

## Purpose
This document defines the boundary between construction change control, neutral project governance, and budget control. It is an integration contract, not a cross-repository implementation shortcut.

## Ownership
- **numou-construction** owns construction variation requests and change orders, BOQ-linked variation items, construction impact evidence, and the construction approval workflow.
- **numou-project** owns neutral project identity, lifecycle, milestones, tasks, and generic project governance. A generic project change request is not a construction variation order.
- **numou-budget** is the authoritative owner of budgets, budget versions/revisions, allocations, commitments, availability checks, and budget-control policy.
- **numou-finance** remains authoritative for accounting, invoices, receivables/payables, and actual settlement.

## Meaning of construction cost impact
A construction variation item's indicative impact is quantity delta multiplied by the proposed unit rate. New currency-aware items must supply an explicit currency and matching quantity/rate units; the resulting `VariationFinancialImpact` carries the amount, currency, and unit basis. The legacy numeric `costImpact()` remains deprecated for compatibility and is not suitable for budget-control requests. Legacy items without currency/unit metadata cannot produce a `VariationFinancialImpact`. This impact is not:
- a budget allocation or budget revision;
- a commitment or reservation of funds;
- an approved contract value change by itself;
- an invoice, payable, receivable, or payment.

Construction must not persist a second authoritative budget or silently increase an approved budget when a variation is approved.

## Approval integration
A future application-level approval workflow should coordinate the following explicitly:
1. Construction validates the variation against its contract, BOQ, scope, evidence, and approval authority.
2. Construction publishes a versioned variation decision containing stable project/contract/change-order identifiers and the proposed financial impact.
3. The integration layer asks numou-budget to evaluate budget availability through the new read-only Construction SPI. Creating a reservation, commitment, or budget revision is a separate future command owned by numou-budget.
4. The construction decision and budget decision are correlated through an idempotent workflow. A budget rejection must not be represented as a successful budget update.
5. Finance receives the resulting approved commercial obligation through its own contract when invoicing or settlement becomes appropriate.

The exact sequencing (budget pre-check, reservation, approval, final commitment) is policy-driven and must be agreed with the budget contract. Do not implement a synchronous direct database dependency between repositories.

## Lifecycle guarantees in this milestone
Construction change orders now have explicit transitions:
- DRAFT -> SUBMITTED -> UNDER_REVIEW -> APPROVED;
- SUBMITTED or UNDER_REVIEW -> REJECTED;
- DRAFT, SUBMITTED, or UNDER_REVIEW -> CANCELLED.

Approval and terminal decisions emit domain events. Rejection and cancellation require a nonblank reason. Approved, rejected, and cancelled change orders cannot be resubmitted or cancelled again.

The domain currently records the construction decision only. It does not claim that a budget reservation, budget revision, contract amendment, invoice, or payment has occurred.

## Follow-up integration work
Before wiring numou-budget, define and version:
- the canonical project and contract reference mapping;
- the budget subject/reference and budget version;
- the difference between budget availability check, reservation, commitment, and revision;
- idempotency key and correlation/causation metadata;
- compensation behavior when construction approval and budget acceptance cannot be completed atomically;
- tenant/actor context propagation and audit requirements.

No cross-service shared tables or direct persistence coupling are permitted.
## Construction budget-control SPI

The Construction SPI now exposes a narrow `BudgetControlPort` with immutable request/decision contracts. It supports a non-mutating availability evaluation only. The request carries project/change-order references, an opaque budget reference, account/dimension selectors, fiscal period, proposed impact as shared `Money`, and idempotency/correlation identifiers. Tenant and actor identity must be resolved from trusted runtime context by the adapter; callers cannot override them in the request.

This is intentionally not yet a Budget adapter. The current `numou-budget` application has availability checks and commitment services, but the cross-capability contract still needs alignment on:
- how a construction budget reference maps to `BudgetId` and account/dimension/period selectors;
- whether variation approval first performs a check, creates a pre-encumbrance, or creates a hard commitment;
- the canonical commitment reference and idempotency semantics;
- whether budget decisions include a version/snapshot reference suitable for audit;
- how WARN decisions are handled by tenant policy.

The port must not be treated as a reservation. A successful evaluation can become stale immediately; any later reservation/commitment must be a distinct idempotent command owned by `numou-budget`.

## Currency-aware variation impact (M05.3)

- `VariationFinancialImpact` is a construction-owned value object for an indicative amount, currency, and quantity unit.
- Currency is explicit; the domain does not infer it from a tenant, project, contract, or budget.
- Quantity and rate units must match exactly. Unit conversion and cross-currency conversion are deliberately outside this value object and require an explicit, governed conversion policy.
- Existing `ChangeOrderItem.create(...)` callers remain source-compatible but create legacy unpriced items. They can use the deprecated numeric calculation for transition purposes, but cannot be passed to a budget adapter as a currency-aware amount.
- The currency-aware factory is additive. Persistence adapters and mappers must be updated before making the new fields mandatory in stored records.
- This milestone does not yet implement partial approval, revised proposal versioning, or commitment creation. An approved proposal must not be edited in place; a revised proposal needs a new version/decision history and an explicit supersession relationship before that lifecycle is added.

## Proposal revisions and line-level decisions (M05.3.2)

The domain now provides immutable proposal snapshots and line-level decision records:

- `VariationProposalRevision` captures a numbered, immutable snapshot of proposal lines. A revision after the initial proposal must identify the exact revision it supersedes.
- `VariationProposalLine` snapshots the source change-order item reference, proposed amount, currency, and description. A revision is single-currency; cross-currency aggregation is not implicit.
- `VariationLineApproval` records a decision against a specific revision and line. Full approval must equal the proposed amount; partial approval must be positive and lower than the proposed amount; rejection must approve zero. Partial approval and rejection require reasons.
- Decisions retain the revision identifier so a later proposal revision cannot rewrite the historical decision.

These are immutable domain contracts, not yet a complete application workflow. The application layer must persist revisions and decisions transactionally, enforce one active/superseding revision under concurrency, authorize reviewers, and publish decisions through the established outbox. The existing ChangeOrder aggregate lifecycle is not yet wired to these records; do not infer that creating a revision or line decision changes the aggregate status, contract baseline, or budget.

A revised proposal is a new snapshot, not an update to an approved revision. Any policy allowing resubmission after rejection or superseding an approved proposal must be explicit and auditable. Budget commitment creation remains a separate command owned by `numou-budget`.


## Lifecycle integration and persistence contract (M05.3.3)

Proposal creation and revision now require the owning `ChangeOrder` aggregate. The aggregate rejects proposal writes when the proposal belongs to another change order or the change order is already APPROVED, APPLIED, REJECTED, or CANCELLED. A revision is therefore not an implicit reopen operation. A future explicit reopen/resubmission command must define its own authorization, event, and audit semantics.

Line-level reviewer decisions are accepted only while the owning change order is UNDER_REVIEW and only for a line in the referenced revision. Full approval must equal the proposal amount; partial approval must be strictly positive and lower than the proposal amount; rejected lines approve zero. This keeps the line decision distinct from the aggregate's final approval decision.

The new `VariationProposalStore` SPI defines the persistence boundary:
- revisions are append-only snapshots;
- appending a revision is a compare-and-set against the expected current revision ID (null for the initial revision), preventing concurrent writers from silently allocating the same next revision;
- a decision must target the current revision and carry a reviewer identity and idempotency key;
- every operation is tenant-scoped, with tenant identity sourced from trusted runtime scope rather than user input;
- adapters must execute writes in the caller's command transaction and use the established transactional outbox for externally visible events.

This milestone adds the domain lifecycle guards and the persistence contract only. It does not claim that a PostgreSQL adapter, schema migration, command handler, reviewer authorization policy, or outbox event mapper has been implemented. Those pieces must be delivered together in the next persistence/application milestone; do not wire the SPI to an in-memory or non-transactional production fallback.

## PostgreSQL proposal-history schema (M05.3.4 foundation)

Migration `V20261225_01__construction_variation_proposal_history.sql` introduces tenant-scoped storage primitives:

- `construction_variation_proposal_head` is the per-tenant/per-change-order serialization point. Writers lock this row, compare the expected current revision ID, append the next numbered revision, and update the head in one transaction.
- `construction_variation_proposal_revision` and `construction_variation_proposal_line` are append-only snapshots. Revision numbers and IDs are unique within the tenant/change order; supersession references remain within that same scope.
- `construction_variation_line_decision` records reviewer decisions against an exact immutable line and revision. Idempotency keys are unique per tenant, and reviewer identity is mandatory.
- Foreign keys use tenant and aggregate identifiers together to prevent cross-tenant references. No foreign key is guessed for the existing ChangeOrder table because its authoritative physical persistence mapping has not been verified.

The schema is a persistence foundation, not a claim that the PostgreSQL adapter is complete. Adapter writes must use the caller-owned transaction, lock the head row for revision compare-and-set, verify idempotency fingerprints before treating a retry as successful, validate the current revision before decisions, and insert corresponding outbox events on the same connection. The migration does not create an alternate outbox or command transaction mechanism. Do not deploy it until the adapter and migration execution plan are reviewed together.

## Transaction-bound PostgreSQL adapter (M05.3.5)

The adapter milestone adds `PgVariationProposalStore`, exposed from `TransactionalCommandContext.variationProposals()`. It uses only the caller-owned `SqlConnection`; no pool connection or nested transaction is acquired.

- Revision append creates/locks the tenant + Change Order head row, checks the expected revision ID and next revision number, inserts the immutable header and lines, compare-and-sets the head, and inserts `VariationProposalRevisionAppended` into the existing outbox in the same transaction.
- Decision recording locks the proposal head while verifying that the requested revision is still current, checks line amount and currency semantics, inserts the reviewer decision, and appends `VariationLineDecisionRecorded` to that same outbox.
- Both writes calculate a SHA-256 request fingerprint and treat an identical idempotency-key retry as success without duplicate rows/events; a key reused for a different payload returns false.
- Reads are tenant-scoped and reconstruct immutable revisions from header and line rows.
- PostgreSQL integration tests cover tenant isolation, retry behavior, revision compare-and-set, decision persistence, outbox insertion, and transaction rollback.

The adapter intentionally does not load or authorize the ChangeOrder aggregate. Application commands must load the aggregate, enforce its DRAFT/SUBMITTED/UNDER_REVIEW lifecycle rules and reviewer authorization, then call the store through the same transaction context. Budget commitments remain a separate command owned by `numou-budget`.

The integration suite requires the repository's PostgreSQL migration bundle and Docker/Dev Services (or a configured migrated PostgreSQL instance). It has not been executed in this implementation session; compilation and runtime compatibility remain to be verified in CI.
