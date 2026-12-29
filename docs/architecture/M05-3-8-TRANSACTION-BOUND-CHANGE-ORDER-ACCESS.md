# M05.3.8 — Transaction-bound ChangeOrder access

## Problem

Variation proposal commands must load and lock the owning `ChangeOrder`, authorize the actor, enforce the aggregate lifecycle, and write proposal history plus outbox/idempotency state in one command transaction.

The existing `ChangeOrderRepository` is a domain SPI whose methods return `CompletionStage`. The repository currently has no PostgreSQL ChangeOrder repository implementation and no canonical PostgreSQL ChangeOrder table/migration. The proposal-history schema intentionally has no foreign key to a presumed ChangeOrder table.

Creating a new table or adapter by assumption would establish a second persistence authority and risk splitting aggregate state from proposal history. This milestone therefore adds the transaction contract and injection seam, but deliberately does not invent storage.

## Changes

- Added `ChangeOrderCommandAccess` to the Construction SPI.
- Exposed `changeOrders()` on `TransactionalCommandContext`; the default fails closed.
- Added `PgChangeOrderCommandAccessFactory`, which receives the exact `SqlConnection` owned by `PgTransactionalCommandRunner`.
- Wired the factory through the runner and PostgreSQL command context while preserving existing constructor overloads.
- Updated `VariationProposalCommandService` to obtain aggregate loading and authorization from the transaction context, not from an independently supplied application context.
- Kept trusted tenant and actor identity in `VariationProposalCommandContext`; tenant is passed explicitly to every access operation.
- Repaired a malformed method boundary in `PgTransactionalCommandContext` that prevented Java compilation.

## Required host adapter contract

A host-supplied `PgChangeOrderCommandAccessFactory` implementation must:

1. Use only the provided connection; never acquire a pool connection.
2. Load the aggregate with a tenant-scoped row lock (`SELECT ... FOR UPDATE` or equivalent).
3. Fail closed when the aggregate is missing or tenant ownership cannot be established.
4. Enforce revise/review authorization using the authenticated actor and trusted tenant.
5. Reconstitute the complete aggregate state needed for lifecycle guards.
6. Save aggregate state and append its domain events through the same command transaction if the command changes aggregate state.

## Deliberate non-goals

- No ChangeOrder table or migration was introduced.
- No duplicate repository implementation or independent transaction was introduced.
- No change to Project, Budget, or Finance ownership.
- No approval/application of a ChangeOrder is implied by proposal revision or line decisions.

## Remaining integration work

The host persistence owner must identify the canonical ChangeOrder storage and implement the factory against it. Until then, the default transaction-context method throws `UnsupportedOperationException`, so proposal commands cannot accidentally run without transaction-bound aggregate access.

Maven compilation and PostgreSQL integration tests have not been run as part of this change. CI must validate constructor compatibility and adapter wiring.
