# Numou Construction — Architecture Audit and Roadmap

**Status:** M0 repository baseline and dependency recovery in progress  
**Last reviewed:** 2026-12-12  
**Source:** [andalus-ai/numou-construction](https://github.com/andalus-ai/numou-construction), with ownership alignment against [Numou Core](https://github.com/andalus-ai/numu).

## 1. Product and architecture decision

This repository is the construction-industry capability of Numou. It owns construction-specific delivery and consultancy invariants, not generic platform capabilities. It must remain usable in a standalone service, a modular monolith, and a distributed deployment without forking business rules.

Conventional construction is the default. Indonesian jurisdictional compliance and Sharia Istisna' are optional, independently testable profiles. A profile must not leak policy into unrelated conventional workflows.

## 2. M0 repository and extraction baseline

The repository contains a multi-module Maven project:

| Area | Observed |
|---|---|
| Modules | `construction-domain`, `construction-spi`, `construction-application`, `construction-adapter` |
| Persistence | PostgreSQL adapters and ordered SQL migrations |
| Reliability | Command idempotency, transactional outbox, lease/retry/terminal-failure handling |
| Tenant safety | Tenant-scoped storage, trusted tenant context, PostgreSQL/RLS test scripts and runbooks |
| BOQ | Revision snapshots, revision allocation, authorization and transaction protocols |
| Consultancy | Engagements, deliverables/history, evidence operations and admin audit |
| Verification | Static contract scripts and opt-in PostgreSQL integration tests |

This is not a greenfield rewrite. Preserve existing BOQ revisioning, consultancy evidence, tenant isolation, idempotency, and outbox guarantees while closing extraction gaps.

### M0 completed in this milestone branch

- [x] Repository ownership, onboarding and contributor/agent guardrails are present on `main`.
- [x] Root POM adopts the Core-owned `tech.kayys.numou:numou-parent:0.1.0-SNAPSHOT` coordinate with empty `relativePath`.
- [x] Construction BOM has its own `numou-construction-bom` identity.
- [x] Construction BOM is included in the five-module root reactor.
- [x] Direct cross-repository Maven coordinates and source evidence are inventoried in [CROSS-REPOSITORY-DEPENDENCY-MATRIX.md](CROSS-REPOSITORY-DEPENDENCY-MATRIX.md).
- [x] Maven model workflow bootstraps the shared parent from the Numou Core source checkout and validates the reactor model.
1. **No root README or repository-local agent guidance was present** in the inspected root tree; this PR adds both.
2. **Shared Maven parent adopted, external resolution still pending.** The root POM now inherits from `tech.kayys.numou:numou-parent:0.1.0-SNAPSHOT` with an empty `relativePath`. CI bootstraps this parent from the Numou Core source checkout; GitHub Packages consumer resolution is not yet proven.
3. **Capability BOM identity and reactor membership corrected.** The copied platform BOM is now `numou-construction-bom`, limited to Construction artifacts and direct dependencies, and included in the root reactor. Its full transitive/public-contract inventory remains a follow-up.
4. **Repository CI added for Maven model validation.** The workflow validates the parent/BOM coordinates and complete reactor model. It does not yet compile modules, run unit tests, run PostgreSQL integration tests, or publish packages.
5. **Release publication remains unverified.** Numou Core declares GitHub Packages distribution, but no GitHub Release or external package-consumer resolution was verified during this audit. Do not equate local CI bootstrap with package publication.
6. Existing technical runbooks, migrations, static checks and PostgreSQL integration scripts remain the verification baseline; preserve them and link them from the root documentation.

### M0 remaining blockers

1. Core shared parent and Foundation artifacts are not proven published/resolvable by an external Maven consumer.
2. `numou-project` and `numou-quantity` repositories exist but were empty at audit time.
3. The expected `numou-scope` repository could not be found, despite Scope coordinates being declared by Construction.
4. Document domain/application source POMs exist, but their `numou-document-modules` and `numou-framework` parent chain and artifact publication are not verified.
5. The model workflow is not a full build: it does not resolve the Numou capability artifacts, compile source, run unit tests, or exercise PostgreSQL integration.

These findings and the exact evidence are maintained in the cross-repository dependency matrix. Repository existence, a BOM entry, or a deployment destination is not proof of a published Maven artifact.

## 3. Capability ownership

| Domain | Owner |
|---|---|
| Construction site/project profile, construction WBS conventions, BOQ and revision lifecycle, progress evidence, variations, contract administration, construction consultancy, HSE, QA/QC, handover and closeout | `numou-construction` |
| Tenant lifecycle/context and shared build foundations | `numu` (Numou Core) |
| Party/person/organization identity | `numou-identity` |
| Generic project lifecycle | `numou-project` |
| Generic scope breakdown and quantity contracts | `numou-scope` / `numou-quantity`, only through verified public contracts |
| Document lifecycle/storage | `numou-document` |
| Money, accounting, payment, billing and settlement | `numou-finance` |
| Procurement, inventory and warehouse | `numou-supply-chain` |
| Worker lifecycle and workforce operations | `numou-workforce` |
| Authentication, authorization and security policy | `numou-security` |

This is the intended ownership model. The current Maven graph must be checked against released artifacts and public APIs before migration is considered complete. Do not add speculative dependencies or use private implementation classes.

## 4. Delivery milestones

### M0 — Repository audit and extraction baseline

- [x] Inspect root layout, module POMs, scripts, migrations and runbooks.
- [x] Record extraction risks and ownership model.
- [x] Add repository onboarding and contributor/agent guardrails.
- [x] Adopt the canonical shared parent coordinate and remove workspace-relative parent coupling.
- [x] Give the Construction BOM a unique identity and include it in the reactor.
- [x] Inventory direct cross-repository dependencies and source availability.
- [x] Add Maven model CI.
- [ ] Verify published shared parent/BOM and all direct capability artifacts in a clean external consumer.
- [ ] Resolve Project, Quantity and Scope source/publication blockers.
- [ ] Compile all modules and run hermetic tests in CI.
- [x] Give the Construction BOM a unique artifactId and include it in the root reactor.
- [x] Adopt the canonical Numou shared parent coordinate with no workspace-relative parent path.
- [x] Add CI for shared-parent bootstrap and Maven model/reactor validation.
- [ ] Verify clean build against published shared Maven artifacts from a clean consumer.
- [ ] Inventory every cross-capability dependency and consumer contract.
- [ ] Extend CI to compilation, hermetic unit tests and opt-in PostgreSQL integration.

**Exit:** reproducible clean consumer build, complete dependency inventory, and documented pre-existing failures. M0 is not fully exited until the unchecked items pass.

### M1 — Consultancy lifecycle hardening

- [x] Implement authorized consultancy command execution and re-authorize completed idempotent replays (M1.2).
- [x] Enforce accepted deliverable immutability and add a competing-review PostgreSQL test source (M1.3).
- [x] Add aggregate/history/outbox rollback integration test source (M1.4).
- [x] Define a Construction-owned exact Document-version lookup SPI and immutable evidence snapshot value contract (M1.5 contract foundation).
- [x] Use Document's public DocumentLinkRepository to create append-only links pinned to immutable document versions.
- [x] Carry the exact deliverable revision through the evidence saga and DocumentLink.aggregateRevision; include a guarded forward migration that refuses ambiguous historical backfills.
- [x] Re-authorize evidence attachment with the target deliverable revision in the application authorization contract.
- [x] Serialize evidence enqueue and submission on the tenant-scoped deliverable row; fail submission until all evidence operations are reconciled as LINKED (including terminal failures) (initial PostgreSQL adapter implementation; integration test source added, execution pending).
- [ ] Include exact evidence link snapshots in immutable deliverable history at submission and acceptance, only after the barrier passes.
- [ ] Verify the host authorization adapter rejects stale revisions and non-attachable lifecycle states.
- [ ] Prove accepted evidence cannot be replaced, removed, or silently advanced to a newer Document version.
- [ ] Execute PostgreSQL revision-pinning, migration, rollback, replay, tenant-isolation, and evidence-immutability tests.
- [ ] Complete lifecycle authorization and integration coverage for all engagement/deliverable commands.

**M1.5 status:** see [CONSULTANCY-EVIDENCE-VERSION-CONTRACT.md](CONSULTANCY-EVIDENCE-VERSION-CONTRACT.md) and [ADR-0002](ADR-0002-consultancy-evidence-freeze.md). Revision-pinned Document links and durable saga revision identity are implemented. The cross-capability race protocol is specified and its enqueue/submit barrier is implemented. Immutable history snapshots, worker crash/recovery proof, host authorization verification, and executed PostgreSQL/CI tests remain open.

**Exit:** complete lifecycle tests against in-memory and PostgreSQL adapters, including authorization, replay, immutable deliverable revisions, and exact-version evidence links.
- [x] Consultancy engagement creation now appends `ConsultancyEngagement.Created` to the transactional outbox in the same transaction as the aggregate write and idempotency outcome.
- [x] Add an opt-in PostgreSQL integration test proving command replay returns the original receipt and does not duplicate the creation event.
- [x] Add `executeAuthorized(...)` so authorization runs before idempotency reservation/replay; migrate all consultancy write handlers to it.
- [x] Add executor tests proving completed replays still authorize and authorization denial prevents replay/action.
- [ ] Audit every non-consultancy caller of the compatibility `execute(...)` API and migrate any authorization-sensitive command.
- [ ] Complete tenant-scoped authorization integration tests for engagement and deliverable commands.
- [ ] Verify create, scope revision, submit, review, reject, resubmit, accept, and close transitions end-to-end.
- [ ] Ensure immutable deliverable revisions and evidence links.
- [ ] Verify transactional persistence, idempotency, and durable event publication for every lifecycle transition.
- [ ] Add concurrency and replay tests for competing reviewers and duplicate commands.

**Exit:** complete lifecycle tests against in-memory and PostgreSQL adapters, including authorization and replay. The creation-outbox PostgreSQL test remains opt-in and has not yet been executed; this M1.2 slice adds executor-level authorization/replay tests.

### M1.3 — Lifecycle concurrency and immutable history

- [x] Define the persistence invariants and PostgreSQL acceptance matrix in [CONSULTANCY-CONCURRENCY-AND-HISTORY.md](CONSULTANCY-CONCURRENCY-AND-HISTORY.md).
- [x] Audit the engagement/deliverable schema, conditional updates, history writes, and outbox transaction boundaries; record findings in the M1.3 contract.
- [x] Preserve existing tenant-scoped conditional lifecycle updates and stale-write conflicts; no duplicate revision/CAS mechanism was introduced.
- [x] Add a PostgreSQL migration that blocks UPDATE/DELETE once a deliverable is ACCEPTED.
- [x] Add PostgreSQL test source for accepted-row mutation rejection and two-transaction accept/reject contention.
- [ ] Execute the new PostgreSQL tests and verify exactly one review transition/history row wins.
- [ ] Freeze evidence links against the accepted revision using public Document contracts; the existing separate Document-link saga is not yet revision-bound or part of the Construction transaction.
- [ ] Add PostgreSQL rollback and replay tests proving aggregate, history, idempotency, and outbox atomicity end-to-end.

**Exit:** the persistence audit is complete, required guards are implemented, and all race/immutability/rollback scenarios pass against PostgreSQL. The current contract document is a design/acceptance artifact only; it is not implementation or test evidence.

### M2 — Indonesian compliance profiles

- [ ] Define a versioned jurisdictional profile and applicability model.
- [ ] Map applicable Indonesian construction/consultancy obligations to evidence, approvals, responsible parties, and effective dates.
- [ ] Keep regulatory rules source-linked, versioned, and reviewable; do not encode unsupported legal assumptions as universal domain invariants.
- [ ] Add compliance evidence and audit trails without hard-coding a single project type.

**Exit:** reviewed requirement-to-control matrix, versioned profile contracts, and tests proving optionality.

### M3 — Optional Sharia Istisna' governance

- [ ] Model Istisna' as an optional contract profile, not the default construction contract.
- [ ] Specify subject matter, agreed specifications, price/payment schedule, delivery/acceptance, variation, defect and dispute governance with domain review.
- [ ] Define approval and evidence requirements and integration contracts to Finance.
- [ ] Keep conventional contracts unaffected; add profile-specific tests and documented boundaries.

**Exit:** reviewed contract invariants, finance integration contract, and tests demonstrating both conventional and Istisna' flows.

### M4 — Commercial and finance integration

- [ ] Integrate payment certificates, retention, advances, variations, claims and settlement through Finance contracts.
- [ ] Keep construction measurement/certification separate from ledger posting and payment execution.
- [ ] Define idempotent commands, durable events, reconciliation and audit behavior.
- [ ] Add contract tests and failure/replay scenarios.

**Exit:** no duplicate Money/ledger/payment implementation; end-to-end contract tests with Finance.

### M4.1 — Construction variation application hardening

- [x] Distinguish variation approval from application and bind each change order to its construction contract (M05.1–M05.2).
- [x] Capture immutable, currency-checked variation valuation snapshots (M05.3).
- [x] Define the trusted-context application command and atomic workflow SPI boundary (M05.4).
- [x] Add tenant-scoped effective contract value, immutable valuation and item-reference PostgreSQL tables (M05.5 persistence foundation).
- [x] Add transaction-bound PostgreSQL balance initialization and compare-and-set valuation persistence primitives.
- [x] Add event-free domain rehydration factories for ConstructionContract, ChangeOrder and ChangeOrderItem, preserving IDs and lifecycle state (M05.7).
- [x] Define additive tenant-scoped canonical contract, change-order and item tables with parent/child foreign keys and aggregate revision columns (M05.8 schema foundation; mapper/store implementation remains open).
- [x] Wire the optional variation operations factory into TransactionalCommandContext and PgTransactionalCommandRunner (M05.6; fail-closed when not configured).
- [ ] Implement one transaction for lifecycle validation, balance CAS, valuation/items, applied-state transition, idempotency completion and outbox append.
- [ ] Add and execute PostgreSQL tests for duplicate/concurrent application, tenant/project/contract mismatch, rollback, and outbox failure.

**M05.7 status:** explicit event-free rehydration factories now exist for contract, change order and item aggregates. Rehydration preserves persisted identifiers and state without emitting creation events; normal subsequent transitions still emit their events. This is a domain prerequisite, not persistence: tenant-scoped PostgreSQL repositories/mappers, lifecycle orchestration, and PostgreSQL integration tests remain open. Do not enable the application handler in a production profile until those items and tests pass. See [M05.7](M05.7-CONSTRUCTION-AGGREGATE-REHYDRATION.md).

**M05.8 status:** an additive schema now defines canonical tenant-scoped contract, change-order and item persistence, including project/contract/parent relationship constraints and aggregate optimistic-lock revisions. It deliberately remains separate from the M05.5 effective-value/valuation ledger. This is schema and persistence-contract work only; no PostgreSQL mapper/store or apply orchestration is claimed. See [M05.8](M05.8-CANONICAL-VARIATION-AGGREGATE-PERSISTENCE.md).

**Exit:** exactly-once effective contract revision under concurrency, immutable valuation history, and atomic outbox/idempotency behavior with tenant isolation.

### M5 — Field operations and ecosystem interoperability

- [ ] Integrate documents/evidence, workforce, supply chain, asset/equipment and project scheduling through public contracts.
- [ ] Add field reporting, safety/quality inspections, RFI/submittals and handover evidence where not already complete.
- [ ] Define versioned API/event contracts and tenant/actor/correlation propagation.
- [ ] Provide composition examples for standalone and modular-monolith deployments.

**Exit:** tested integrations without private cross-capability dependencies or shared-table coupling.

### M6 — Production readiness and release

- [ ] Clean Maven build using published parent/BOM and all required capability artifacts.
- [ ] Unit, architecture, PostgreSQL, tenant isolation, concurrency, idempotency and outbox tests in CI.
- [ ] Reproducible release/publish pipeline with version/tag validation and immutable artifacts.
- [ ] Migration rehearsal, backup/restore and operational runbooks.
- [ ] Observability for command failures, outbox lag/dead letters, consultancy lifecycle and tenant-scoped operations.
- [ ] Consumer compatibility and deployment documentation.

**Exit:** reproducible CI/release evidence, clean consumer build, and documented operational acceptance.

## 5. Cross-cutting acceptance criteria

Every milestone that changes behavior must preserve:

- Tenant isolation and trusted tenant/actor context.
- Authorization at application boundaries.
- Idempotent command handling and explicit conflict semantics.
- Atomic persistence of state transitions and outbox records.
- Durable event delivery with bounded retry, lease fencing, terminal failure and safe replay.
- Immutable approved revisions and auditable evidence history.
- Versioned public contracts and compatibility/migration notes.
- Tests at domain, application, adapter, and integration boundaries as appropriate.

## 6. Build and release gate

Numou Core owns the shared `tech.kayys.numou:numou-parent` and platform `numou-bom`. Construction owns `numou-construction-bom`, which manages only Construction artifacts and direct Numou dependencies. The Maven model workflow checks out Core source and installs the parent into the runner's local Maven cache; this is deliberately not represented as proof of GitHub Packages publication or consumer resolution.

Before full CI or publication is enabled:
Numou Core's [Maven extraction strategy](https://github.com/andalus-ai/numu/blob/main/docs/architecture/MAVEN-REPOSITORY-EXTRACTION-STRATEGY.md) defines the shared `tech.kayys.numou:numou-parent` and `numou-bom` artifacts. Construction has adopted the parent coordinate and added source-bootstrap model validation. External artifact resolution remains a release gate until the parent, platform BOM and all direct dependencies are published and resolved by a clean consumer with read credentials.

1. Publish the shared parent, platform BOM, and Foundation artifacts with immutable release coordinates.
2. Publish Project, Quantity, and Scope contracts or revise the declared ownership/dependency graph.
3. Publish Document's module parent POM and domain/application artifacts with its full parent chain.
4. Add a clean consumer fixture that imports the Construction BOM and resolves every direct dependency from the configured package repository.
5. Extend CI to compile, run hermetic tests, and provision PostgreSQL for integration tests.

Release publication must be gated on successful verification, version/tag validation, and dependency resolution. No workflow should claim a package is published before the package registry confirms it.

## 7. Governance

- Update this roadmap when milestone scope or status changes.
- Record durable ownership changes in an ADR and align Numou Core's Domain Capability Matrix.
- Do not delete old monorepo source or claim migration complete until destination builds, artifact publication, consumer migration, data/schema compatibility, and rollback are verified.
- Prefer one coherent PR per milestone rather than many tiny PRs.
