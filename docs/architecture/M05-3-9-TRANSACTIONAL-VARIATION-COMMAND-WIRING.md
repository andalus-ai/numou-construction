# M05.3.9 — Transactional variation command wiring

## Findings from the main-branch review

The earlier M05.3.8 draft was closed without merge after its parent proposal-command branch was merged. The merged command service still obtained ChangeOrder access from the trusted identity context, while the PostgreSQL transaction context had no ChangeOrder access capability. The PostgreSQL context also contained a malformed method boundary between `variationProposals()` and `variationApplications()`.

The repository exposes a domain `ChangeOrderRepository` SPI, but no PostgreSQL implementation or established ChangeOrder table/migration was found. The existing proposal-history migration intentionally avoids a foreign key to an assumed ChangeOrder table.

## Changes

- Added `ChangeOrderCommandAccess` as an asynchronous Construction SPI.
- Exposed it through `TransactionalCommandContext`; the default fails closed.
- Added `PgChangeOrderCommandAccessFactory`, supplied with the exact `SqlConnection` held by the command runner.
- Wired the factory through `PgTransactionalCommandRunner` and `PgTransactionalCommandContext`, preserving existing constructor overloads.
- Moved ChangeOrder loading and revise/review authorization out of `VariationProposalCommandContext`. That context now carries trusted tenant and actor identity only.
- Updated `VariationProposalCommandService` to compose asynchronous aggregate loading and authorization before executing proposal persistence operations.
- Repaired the malformed PostgreSQL transaction-context method boundary.

## Why the access SPI is asynchronous

The adapter uses Vert.x Mutiny SQL APIs. A synchronous repository method would either block the event loop or require an unsafe hidden thread/connection boundary. The access port therefore returns `Uni` for both aggregate loading and authorization.

## Security and transaction contract

A host-supplied factory implementation must:

1. Use only the provided `SqlConnection`; it must not acquire a separate pool connection.
2. Query by trusted tenant and ChangeOrder ID and lock the aggregate row for update.
3. Return a reconstituted aggregate without emitting a creation event.
4. Enforce revise/review authorization using trusted actor and tenant context and fail closed.
5. Ensure any aggregate writes and outbox inserts use this same transaction.

## Deliberate non-goals

No ChangeOrder table, migration, or duplicate persistence implementation was created. The repository does not yet establish the canonical physical schema, tenant ownership model, or authorization policy for ChangeOrders. Inventing those would risk creating a second source of truth.

Until the host persistence owner supplies `PgChangeOrderCommandAccessFactory`, the transaction context's default implementation throws `UnsupportedOperationException`; variation commands fail closed.

## Validation status

Maven compilation and PostgreSQL integration tests have not been run in this environment. CI must verify the source-level integration and host adapter implementation. This milestone does not claim a concrete ChangeOrder PostgreSQL adapter is complete.
