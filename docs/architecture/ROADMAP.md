# Numou Construction — Architecture Audit and Roadmap

**Status:** M0 baseline recorded; extraction hardening in progress  
**Last reviewed:** 2026-12-08  
**Source:** [andalus-ai/numou-construction](https://github.com/andalus-ai/numou-construction), with ownership alignment against [Numou Core](https://github.com/andalus-ai/numu).

## 1. Product and architecture decision

This repository is the construction-industry capability of Numou. It owns construction-specific delivery and consultancy invariants, not generic platform capabilities. It must remain usable in a standalone service, a modular monolith, and a distributed deployment without forking business rules.

Conventional construction is the default. Indonesian jurisdictional compliance and Sharia Istisna' are optional, independently testable profiles. A profile must not leak policy into unrelated conventional workflows.

## 2. M0 repository audit — observed baseline

The repository currently contains a multi-module Maven project:

| Area | Observed |
|---|---|
| Modules | `construction-domain`, `construction-spi`, `construction-application`, `construction-adapter` |
| Persistence | PostgreSQL adapters and ordered SQL migrations |
| Reliability | Command idempotency, transactional outbox, lease/retry/terminal-failure handling |
| Tenant safety | Tenant-scoped storage, trusted tenant context, PostgreSQL/RLS test scripts and runbooks |
| BOQ | Revision snapshots, revision allocation, authorization and transaction protocols |
| Consultancy | Engagements, deliverables/history, evidence operations and admin audit |
| Verification | Static contract scripts and opt-in PostgreSQL integration tests |

The source tree has hundreds of Java files and a meaningful test/runbook surface. This is not a greenfield rewrite. Preserve existing BOQ revisioning, consultancy evidence, tenant isolation, idempotency, and outbox guarantees while closing extraction gaps.

### M0 findings requiring follow-up

1. **No root README or repository-local agent guidance was present** in the inspected root tree; this PR adds both.
2. **Shared Maven parent adopted, external resolution still pending.** The root POM now inherits from `tech.kayys.numou:numou-parent:0.1.0-SNAPSHOT` with an empty `relativePath`. CI bootstraps this parent from the Numou Core source checkout; GitHub Packages consumer resolution is not yet proven.
3. **Capability BOM identity and reactor membership corrected.** The copied platform BOM is now `numou-construction-bom`, limited to Construction artifacts and direct dependencies, and included in the root reactor. Its full transitive/public-contract inventory remains a follow-up.
4. **Repository CI added for Maven model validation.** The workflow validates the parent/BOM coordinates and complete reactor model. It does not yet compile modules, run unit tests, run PostgreSQL integration tests, or publish packages.
5. **Release publication remains unverified.** Numou Core declares GitHub Packages distribution, but no GitHub Release or external package-consumer resolution was verified during this audit. Do not equate local CI bootstrap with package publication.
6. Existing technical runbooks, migrations, static checks and PostgreSQL integration scripts remain the verification baseline; preserve them and link them from the root documentation.

These are repository observations, not claims that every module or workflow is broken. The actual clean build, package publication, integration tests, and consumer compatibility remain to be demonstrated.

## 3. Capability ownership

| Domain | Owner |
|---|---|
| Construction site/project profile, construction WBS conventions, BOQ and revision lifecycle, progress evidence, variations, contract administration, construction consultancy, HSE, QA/QC, handover and closeout | `numou-construction` |
| Tenant lifecycle/context | `numu` (Numou Core) |
| Party/person/organization identity | `numou-identity` |
| Generic project lifecycle | `numou-project` |
| Generic scope breakdown and quantity contracts | `numou-scope` / `numou-quantity`, only through verified public contracts |
| Document lifecycle/storage | `numou-document` |
| Money, accounting, payment, billing and settlement | `numou-finance` |
| Procurement, inventory and warehouse | `numou-supply-chain` |
| Worker lifecycle and workforce operations | `numou-workforce` |
| Authentication, authorization and security policy | `numou-security` |

This is the destination ownership model. The current Maven dependency graph must be checked against released artifacts and public APIs before migration is considered complete. Do not add speculative dependencies or use private implementation classes.

## 4. Delivery milestones

### M0 — Repository audit and extraction baseline

- [x] Inspect current root layout, module POMs, scripts, migrations and runbooks.
- [x] Record the extraction risks and ownership model.
- [x] Add repository onboarding and contributor/agent guardrails.
- [x] Give the Construction BOM a unique artifactId and include it in the root reactor.
- [x] Adopt the canonical Numou shared parent coordinate with no workspace-relative parent path.
- [x] Add CI for shared-parent bootstrap and Maven model/reactor validation.
- [ ] Verify clean build against published shared Maven artifacts from a clean consumer.
- [ ] Inventory every cross-capability dependency and consumer contract.
- [ ] Extend CI to compilation, hermetic unit tests and opt-in PostgreSQL integration.

**Exit:** reproducible baseline, dependency inventory, and documented pre-existing failures.

### M1 — Consultancy lifecycle hardening

- [ ] Complete tenant-scoped authorization for engagement and deliverable commands.
- [ ] Verify create, scope revision, submit, review, reject, resubmit, accept, and close transitions.
- [ ] Ensure immutable deliverable revisions and evidence links.
- [ ] Verify transactional persistence, idempotency, and durable event publication.
- [ ] Add concurrency and replay tests for competing reviewers and duplicate commands.

**Exit:** complete lifecycle tests against in-memory and PostgreSQL adapters, including authorization and replay.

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

Numou Core's [Maven extraction strategy](https://github.com/andalus-ai/numu/blob/main/docs/architecture/MAVEN-REPOSITORY-EXTRACTION-STRATEGY.md) defines the shared `tech.kayys.numou:numou-parent` and `numou-bom` artifacts. Construction has adopted the parent coordinate and added source-bootstrap model validation. External artifact resolution remains a release gate until the parent, platform BOM and all direct dependencies are published and resolved by a clean consumer with read credentials.

The construction BOM must be named `numou-construction-bom` and manage this repository's artifacts plus only verified public dependencies. It must not duplicate the platform BOM or import another capability's implementation stack indiscriminately.

Release CI must build the root reactor, run static/architecture checks, run hermetic unit tests, and execute PostgreSQL integration tests in a provisioned database service. Publication must be gated on tags, successful verification, and dependency resolution. No release workflow should claim a package is published before the package registry confirms it.

## 7. Governance

- Update this roadmap when milestone scope or status changes.
- Record durable ownership changes in an ADR and align Numou Core's Domain Capability Matrix.
- Do not delete old monorepo source or claim migration complete until destination builds, artifact publication, consumer migration, data/schema compatibility, and rollback are verified.
- Prefer one coherent PR per milestone rather than many tiny PRs.
