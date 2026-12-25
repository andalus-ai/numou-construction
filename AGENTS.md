# Numou Construction Contributor and Agent Guidelines

These rules apply to human contributors and AI coding agents.

## Before changing code

1. Read [README.md](README.md), [the construction roadmap](docs/architecture/ROADMAP.md), and the relevant runbooks under `docs/`.
2. Inspect the existing domain model, application ports, adapters, migrations, tests, and scripts before proposing new abstractions.
3. Identify the business invariant and its owning capability. Construction-specific behavior belongs here; shared identity, tenancy, project, finance, document, workforce, supply-chain, and security behavior remains with its canonical owner.
4. Verify dependency versions and artifact availability. Do not infer that a repository link means a Maven artifact has been published.

## Domain and dependency boundaries

- Keep domain code independent of HTTP, CDI, Quarkus runtime wiring, persistence frameworks, SQL, message brokers, cloud SDKs, and vendor-specific infrastructure.
- Keep dependencies directed inward: adapters implement SPI/application ports; application orchestrates domain behavior; domain does not import adapters.
- Integrate across capabilities through documented public contracts, stable identifiers, and versioned API/event contracts. Do not reach into another repository's private classes, tables, repositories, or migrations.
- Do not create duplicate owners for Money, tenant lifecycle/context, Party/Organization, project lifecycle, document storage, finance/ledger/payment, inventory, or workforce lifecycle.
- Keep construction WBS, BOQ, progress, measurement evidence, and commercial certification distinct where their invariants differ. Do not generalize a construction-specific aggregate into a universal project/scope model.
- Keep quantity and price semantics separate. Enforce unit compatibility and explicit conversion/rounding policies.
- Preserve approved revisions and immutable evidence history. Never overwrite an approved BOQ baseline or accepted deliverable in place.
- Every consultancy evidence relationship must pin both the immutable Document version and the exact Construction deliverable revision. Never infer a revision from the mutable current row during asynchronous retries; re-authorize the requested revision before the Document link write.
- **Evidence freeze rule:** never snapshot links during submission by issuing an uncoordinated Document read. New evidence enqueue and submit must serialize on the same tenant-scoped Construction deliverable lock. Worker claim/fence must retain a durable `PENDING`/`RETRYABLE_FAILURE` marker until the Document write is reconciled; submission fails closed while such a marker exists. See [ADR-0002](docs/architecture/ADR-0002-consultancy-evidence-freeze.md).
- Document link persistence and Construction lifecycle persistence are separate capability transactions. Do not claim distributed atomicity; use durable operation state, idempotent retries, lease fencing, and explicit reconciliation.
- Conventional construction must work without Indonesian-specific or Sharia-specific configuration. Jurisdictional and contractual profiles must be explicit, optional, versioned, and independently tested.
- Model Istisna' as an optional contract/governance profile with explicit acceptance, delivery, variation, and payment conditions. Do not apply Sharia rules to ordinary construction contracts.
- Do not treat a tenant ID or resource ID supplied by a caller as authorization. Derive trusted tenant and actor context at the application boundary and enforce tenant isolation in persistence.
- For retried commands, define idempotency scope and payload-conflict behavior. For durable side effects, use transactional outbox/inbox semantics where required; make retries, lease fencing, terminal failures, and replay observable.
- Treat idempotency keys only as replay identifiers, never as authorization credentials. Security-sensitive commands must authorize every submission, including completed replays, through `IdempotentCommandExecutor.executeAuthorized(...)` before returning a stored outcome. See [the idempotency authorization contract](docs/architecture/IDEMPOTENCY-AUTHORIZATION.md).

## Persistence and migrations

- Preserve tenant keys and tenant-scoped uniqueness in all relevant constraints.
- Apply tenant context on the same transaction connection used for tenant-sensitive SQL. Test commit, rollback, pool reuse, and concurrent tenant requests.
- Test with the real application/relay database roles; superuser/table-owner tests alone do not prove RLS isolation.
- Migrations must be forward-only, ordered, repeatable through the supported migration tool, and accompanied by preflight/postflight or rollback guidance when data semantics change.
- Do not apply starter SQL or test fixtures directly to production.

## Testing and verification

- Add domain tests for invariants and state transitions.
- Add application tests for authorization, trusted context, idempotency, and command atomicity.
- Add PostgreSQL integration tests for constraints, transaction behavior, RLS, tenant isolation, outbox leasing/fencing, and concurrent updates where relevant.
- Run the narrowest affected tests first, then the relevant Maven reactor and repository validation scripts.
- Distinguish unit/static checks from database integration and clean-build evidence. Report skipped tests and environment failures accurately.
- Never disable or weaken a test or architecture check merely to make CI green.
- Never claim compilation, test, publication, deployment, or merge success without tool evidence.

## Pull requests and architecture

A coherent milestone PR should explain the problem, ownership boundary, changed contracts/data/events, compatibility and migration implications, tests run, and remaining risks. Prefer substantial milestone PRs over one PR per small change.

Do not silently change public API, event, schema, tenant-security, idempotency, or revision semantics. Record durable cross-capability decisions in an ADR and update the roadmap when milestone status changes.

Do not merge PRs or make destructive repository changes without explicit user authorization.
