# M05.3.6 — Variation proposal application commands

## Scope

This milestone adds application orchestration for immutable variation proposal
revisions and reviewer decisions. It connects the domain contracts to the
transaction-scoped `VariationProposalStore` through
`VariationProposalCommandService`.

## Command guarantees

- Tenant and actor identifiers come only from trusted runtime command context.
- The change order is loaded for update inside the same transaction as proposal
  persistence; adapters must implement `ChangeOrderAccess` using the supplied
  `TransactionalCommandContext`, not an independent connection.
- Revision commands enforce the aggregate lifecycle guard and reviewer/reviser
  authorization before writing.
- Decision commands target only the current revision and a line contained in it.
- Idempotency keys are required and bounded to 255 characters; the persistence
  adapter fingerprints the full request and rejects key reuse with a different
  payload.
- The proposal store remains responsible for compare-and-set revision append,
  decision uniqueness, and transactional outbox insertion.

## Deliberate non-effects

- Recording a line decision does not call `ChangeOrder.approve()`.
- Partial approvals remain line decisions; they do not imply aggregate approval.
- No operation changes the construction contract baseline.
- No operation creates a Budget commitment/revision/allocation or a Finance
  invoice/payment. Those remain commands owned by their respective contexts.
- Budget availability evaluation/reservation remains a separate integration.

## Adapter obligations before production wiring

The application context's `changeOrders(transaction)` implementation must:
1. derive tenant scope from trusted authenticated execution context;
2. load and lock the change order using the transaction-bound connection;
3. fail closed if the aggregate is absent or the actor lacks the required
   permission; and
4. avoid returning an aggregate loaded outside the command transaction.

The current PostgreSQL proposal store and command runner provide the transaction
boundary for proposal rows/outbox. A concrete transaction-bound ChangeOrder
repository/access adapter and end-to-end application tests are still required
before this service can be wired into an API or declared production-ready.
