# Construction Variation and Budget Ownership

## Purpose
This document defines the boundary between construction change control, neutral project governance, and budget control. It is an integration contract, not a cross-repository implementation shortcut.

## Ownership
- **numou-construction** owns construction variation requests and change orders, BOQ-linked variation items, construction impact evidence, and the construction approval workflow.
- **numou-project** owns neutral project identity, lifecycle, milestones, tasks, and generic project governance. A generic project change request is not a construction variation order.
- **numou-budget** is the authoritative owner of budgets, budget versions/revisions, allocations, commitments, availability checks, and budget-control policy.
- **numou-finance** remains authoritative for accounting, invoices, receivables/payables, and actual settlement.

## Meaning of construction cost impact
A construction variation item's costImpact() is an indicative calculation of quantity delta multiplied by the proposed unit rate. It is not:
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
