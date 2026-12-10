# Consultancy lifecycle transaction atomicity

**Milestone:** M1.4  
**Scope:** PostgreSQL rollback evidence for a deliverable transition.

## Invariant

A consultancy lifecycle transition that persists the aggregate, appends its immutable history snapshot, and writes its integration event must commit or roll back all three writes together. A failure after any of those writes must not leave a partially visible transition.

## Test added

`ConsultancyLifecycleAtomicityIntegrationTest` creates a draft deliverable, then deliberately fails after:
1. the conditional deliverable update to `SUBMITTED`;
2. the append-only history insert;
3. the transactional outbox insert.

After the transaction fails, the test reads the aggregate and both append-only tables independently. It requires the deliverable to remain `DRAFT`, with zero matching history rows and zero matching outbox rows.

## Boundaries

- This test exercises the PostgreSQL transaction runner and persistence operations directly.
- It does not claim that command idempotency records are covered by this rollback scenario.
- It does not replace the M1.3 concurrent accept/reject test or prove the PostgreSQL suite has run.
- CI execution against the configured PostgreSQL integration environment remains required.

## Acceptance

The test passes only if aggregate, history, and outbox writes share the same database transaction and the runner rolls back on a failed asynchronous operation.
