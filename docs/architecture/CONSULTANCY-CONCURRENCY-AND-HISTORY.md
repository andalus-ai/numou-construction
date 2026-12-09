# Consultancy concurrency and immutable history contract

**Status:** M1.3 implementation in progress. The current branch adds a database guard and PostgreSQL test source; tests have not yet been executed.

## Purpose

Consultancy lifecycle commands must remain correct when requests are retried, two authorized reviewers act concurrently, a process fails between writes, or an accepted deliverable is later revised. Application-level preflight checks are not concurrency control: the database transaction must decide which competing transition wins.

This contract applies to engagement and deliverable lifecycle writes. It does not prescribe a new generic workflow engine or duplicate shared Numou audit/document capabilities.


## Audit findings and implementation status

The audit of the M1.2 base found that several requested controls already exist and should be preserved rather than reimplemented:

- Engagement lifecycle updates are tenant-scoped conditional SQL updates guarded by expected status and scope revision.
- Deliverable lifecycle updates are tenant-scoped conditional SQL updates guarded by expected status and revision. A zero-row update raises a concurrency conflict.
- Deliverable history is stored as point-in-time snapshots, tenant-scoped, and protected by a database trigger against UPDATE and DELETE.
- Consultancy lifecycle handlers append history (for deliverables) and outbox events through the transaction-bound command context after the conditional update. The PostgreSQL transaction runner rolls back the transaction when the returned Uni fails.
- Existing integration tests cover stale engagement/deliverable writes sequentially; they do not previously establish the competing review race with two transactions.

This implementation branch adds a database trigger that rejects UPDATE or DELETE of a deliverable whose persisted status is already ACCEPTED. It also adds PostgreSQL test source for direct mutation attempts and two simultaneous transactions that both read SUBMITTED before attempting ACCEPT/REJECT. These tests still require execution against the configured PostgreSQL integration environment.

**Remaining evidence limitation:** the consultancy history snapshot currently records title/description/review metadata but not the Document link IDs or a deliverable revision binding for each evidence link. Document links are owned by the Document capability and attached through a separate saga; they are not part of the Construction command transaction. Therefore this branch does not claim that accepted evidence relationships are frozen. A follow-up must define a version-pinned evidence snapshot/close rule through public Document contracts, without reaching into Document tables or pretending the cross-capability saga is atomic.

## Required persistence invariants

1. **Single winning transition.** A state-changing command updates a tenant-scoped aggregate only when persisted state and expected revision still match command preconditions. The affected-row count is authoritative; zero rows means stale/conflicting state and must not be reported as success.
2. **Monotonic aggregate revision.** Every successful state transition advances the aggregate revision exactly once. A stale writer cannot overwrite a newer revision.
3. **Atomic side effects.** Aggregate state, immutable history/revision records, idempotency completion, and lifecycle outbox events commit or roll back together.
4. **Append-only history.** A history entry records the transition from prior state/revision to new state/revision, actor, tenant, timestamp, and command/correlation reference available in the established contract. Existing history is never updated to represent a later state.
5. **Accepted deliverable immutability.** Acceptance freezes the exact submitted deliverable revision and its evidence references. A later change creates a new revision related to the accepted revision; it must not mutate accepted content or rewrite its evidence links.
6. **Competing review outcomes.** Accept and reject (and other mutually exclusive review outcomes) cannot both succeed for the same submitted revision. Exactly one conditional transition may win.
7. **Tenant boundary.** Every lookup, conditional update, history insert, and uniqueness constraint includes trusted tenant scope. A caller-provided resource ID or organization ID is not sufficient authorization.
8. **Replay semantics.** A completed matching idempotency replay returns the original outcome only after fresh authorization. A stale or conflicting new command must not append history or emit another lifecycle event.

## Persistence design guidance

- Prefer a compare-and-set update guarded by tenant ID, aggregate ID, expected status, and expected revision, with a revision increment in the same statement.
- Enforce tenant-scoped uniqueness for the tuple (tenant, aggregate, revision) for history/revision identities.
- Insert immutable history and outbox records in the same database transaction as the successful conditional update.
- Treat a zero-row conditional update as a domain/application conflict; do not retry it as an unconditional write.
- Reuse an existing revision/version column or equivalent transition guard. Add a migration only after confirming that no current column/constraint provides the invariant.
- Do not add a second audit store or copy Document evidence payloads into consultancy history. Persist stable evidence/document references and the revision identity needed to prove what was reviewed.

## Required PostgreSQL integration scenarios

| Scenario | Expected result |
|---|---|
| Two transactions accept and reject the same submitted revision | Exactly one commits; loser receives conflict; one history row and one matching event exist |
| Two transactions accept the same submitted revision | One transition/history/event; the other is a stale conflict or authorized idempotent replay |
| Two updates use the same expected aggregate revision | One wins; the other cannot overwrite the newer revision |
| Accepted revision followed by a requested change | Accepted content and evidence references remain unchanged; a new revision is appended |
| Failure after aggregate update but before history/outbox completion | Entire transaction rolls back; no partial state/history/event/idempotency completion |
| Same idempotency key and same request after completion | Fresh authorization runs; original receipt is returned; no additional history/event |
| Same key with a different payload | Conflict; no mutation/history/event |
| Cross-tenant resource identifier | No resource disclosure, mutation, history append, or event emission |

Tests must use separate database connections and transactions with an explicit synchronization barrier. Sequential tests do not prove race safety. Assertions should inspect persisted rows and outbox contents after both transactions finish, not only returned receipts.

## Implementation sequence

1. Inspect consultancy aggregate schema, repositories, SQL updates, history model, outbox writers, and existing PostgreSQL fixtures.
2. Identify existing revision/CAS/unique constraints and preserve them; document any missing invariant before changing schema.
3. Add the narrowest conditional transition primitive in the owning Construction adapter/application port.
4. Apply it to mutually exclusive engagement and deliverable transitions without moving domain policy into SQL.
5. Add the PostgreSQL scenarios above, including deterministic concurrent accept/reject and rollback tests.
6. Update migration/runbook documentation and the M1 roadmap only after code and test evidence exists.

## Verification boundary

The repository's `pg-integration` profile is opt-in and requires a reachable PostgreSQL database with migrations applied. A normal Maven build excludes `*IntegrationTest` classes. Report unit/static checks separately from PostgreSQL integration evidence. Do not mark M1.3 complete until the race and immutability scenarios execute successfully against PostgreSQL.
