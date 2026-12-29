# Numou Construction

Construction-industry capabilities for the Numou platform: construction project delivery, consultancy engagements, site execution, commercial controls, evidence, and contract administration.

This repository is an independently maintained capability extracted from [Numou Core](https://github.com/andalus-ai/numu). It is intended to be reusable in a standalone application, a modular monolith, or a distributed deployment. Deployment topology must not change construction business invariants.

> **Migration status:** extraction and hardening are ongoing. The presence of modules or adapters in this repository does not by itself establish that the repository builds independently, that all dependencies are published, or that production integration is complete. See the [architecture roadmap](docs/architecture/ROADMAP.md) and [cross-repository dependency matrix](docs/architecture/CROSS-REPOSITORY-DEPENDENCY-MATRIX.md).

## Scope and ownership

This repository owns construction-specific rules and workflows, including:

- Construction project profiles and site execution.
- Construction Work Breakdown Structures (WBS), where construction-specific semantics apply.
- Bill of Quantities (BOQ), revisions, measurement evidence, and commercial review.
- Progress measurement, variations, contract administration, and payment certification.
- Construction consultancy engagements, scoped deliverables, review cycles, and evidence operations.
- HSE, quality, field reporting, handover, warranty, and closeout as these capabilities are implemented.

It does **not** become the owner of generic Numou capabilities merely because construction consumes them. Reuse public contracts from the owning repositories:

| Concern | Expected owner / integration |
|---|---|
| Tenant lifecycle and tenant context | [Numou Core](https://github.com/andalus-ai/numu) |
| Party, person, organization and contact identity | [Numou Identity](https://github.com/andalus-ai/numou-identity) |
| Project identity and generic project lifecycle | [Numou Project](https://github.com/andalus-ai/numou-project) |
| Generic scope breakdown and quantity semantics | Numou Scope and [Numou Quantity](https://github.com/andalus-ai/numou-quantity); artifact/source status is tracked in the dependency matrix |
| Document storage and document lifecycle | [Numou Document](https://github.com/andalus-ai/numou-document) |
| Accounting, money, payment, billing and settlement | [Numou Finance](https://github.com/andalus-ai/numou-finance) |
| Procurement, inventory and warehouse | [Numou Supply Chain](https://github.com/andalus-ai/numou-supply-chain) |
| Workforce and worker lifecycle | [Numou Workforce](https://github.com/andalus-ai/numou-workforce) |
| Authentication and authorization policy | [Numou Security](https://github.com/andalus-ai/numou-security) |

This is the intended ownership model, not proof that every referenced artifact is already published or consumed. Construction must depend on released public contracts, never another capability's private persistence model or internal classes.

## Architecture

The Maven reactor separates:

- `construction-domain`: construction business invariants and domain model.
- `construction-spi`: ports and provider contracts.
- `construction-application`: use cases and orchestration.
- `construction-adapter`: persistence and infrastructure adapters.
- `bom`: Construction-owned dependency version alignment (`numou-construction-bom`).

The intended dependency direction is inward: adapters implement ports; application coordinates domain behavior; domain remains independent of frameworks, databases, brokers, and transport protocols. Security-sensitive commands must re-authorize every idempotent replay; see [the idempotency authorization contract](docs/architecture/IDEMPOTENCY-AUTHORIZATION.md).

## Build and verification

The root project and Construction BOM now inherit from the canonical Core parent coordinate:

`tech.kayys.numou:numou-parent:0.1.0-SNAPSHOT`

Both use an empty Maven `relativePath`; they do not depend on a sibling Core checkout. The Core source POM is at [`core/parent/pom.xml`](https://github.com/andalus-ai/numu/blob/main/core/parent/pom.xml). The Construction BOM is named `numou-construction-bom` and is included in the root reactor.

**Standalone dependency resolution is not yet proven.** Core's parent configures a GitHub Packages deployment destination, but publication and external consumer access were not verified. Construction also directly references Project and Quantity artifacts whose repositories are empty at audit time, Scope artifacts whose expected repository could not be found, and Document artifacts whose parent-POM publication chain is not verified.

The [cross-repository dependency matrix](docs/architecture/CROSS-REPOSITORY-DEPENDENCY-MATRIX.md) records the evidence and release blockers. The repository-local Maven-model workflow bootstraps the shared parent from a pinned Core source checkout and runs Maven `validate`; this proves model consistency only. It does not prove external package resolution, compilation, unit tests, PostgreSQL integration, or release readiness.
The Construction reactor now inherits from the repository-neutral `tech.kayys.numou:numou-parent:0.1.0-SNAPSHOT` using an empty `relativePath`. The canonical parent source is `core/parent/pom.xml` in [Numou Core](https://github.com/andalus-ai/numu); the platform-wide `numou-bom` is separately owned by Core, while this repository publishes `numou-construction-bom`.

The shared parent configures GitHub Packages as its deployment destination at `https://maven.pkg.github.com/andalus-ai/numu` (`distributionManagement`). No Core release/tag or successful external package resolution was verified during this milestone, so independent consumer resolution is **not yet proven**. The Construction CI therefore checks out Core, installs only the canonical shared parent into its isolated Maven cache, and validates the complete Construction Maven model. This is a model-validation gate, not a compilation or unit-test pass.

For external consumers, configure Maven credentials for server id `github` and ensure the matching parent, platform BOM, and capability artifacts have been published to GitHub Packages. The next release gate must verify a clean consumer build using only published artifacts. See [Maven dependency ownership](docs/architecture/MAVEN-DEPENDENCY-OWNERSHIP.md) and [Maven extraction strategy in Numou Core](https://github.com/andalus-ai/numu/blob/main/docs/architecture/MAVEN-REPOSITORY-EXTRACTION-STRATEGY.md).

Current verification entry points include:

- `scripts/run-phase1-static-checks.sh`
- `scripts/run-phase1-validation.sh`
- `scripts/verify-real-repository-readiness.sh`
- PostgreSQL-specific scripts under `scripts/` (require the documented database setup).

These checks have different assurance levels. Static contract checks are not substitutes for compiling the complete Maven reactor or exercising PostgreSQL tenant isolation, transaction boundaries, and outbox behavior. Consult the relevant runbooks before interpreting a pass.

## Development

Read [AGENTS.md](AGENTS.md) before making changes. Architecture decisions, current gaps, milestone acceptance criteria, and cross-capability boundaries are maintained in [docs/architecture/ROADMAP.md](docs/architecture/ROADMAP.md).

## Product direction

Construction is conventional-by-default and supports optional jurisdictional and contractual profiles. Indonesian compliance requirements and Sharia Istisna' contract governance are additive profiles; neither may be imposed on conventional construction engagements.


## Project extension integration

Construction remains the owner of BOQ, quantity surveying, site execution, construction-specific WBS semantics, contracts, variations, claims, certifications, HSE, QA/QC and handover. Generic project identity and lifecycle remain owned by [Numou Project](https://github.com/andalus-ai/numou-project).

When integrating with Project, consume its published public SPI (including the neutral extension descriptor and project-to-extension resource reference) only after verifying artifact publication and clean external Maven resolution. Construction owns the referenced site/BOQ/contract aggregates and their state; Project stores at most a neutral link. Do not add Construction fields to Project aggregates, depend on Project private implementation classes, or share persistence tables. Removing a link must not cascade-delete a Construction resource. Tenant and actor authorization must be enforced using trusted runtime context.


## Current improvement work

See [M03 Construction improvement audit](docs/architecture/M03-CONSTRUCTION-IMPROVEMENT-AUDIT.md) for capability ownership, Project integration boundaries and the prioritized hardening roadmap. The first lifecycle hardening change guards contract transitions and emits explicit suspend, terminate and close domain events.


### Construction variation and budget boundary

See [Construction Variation and Budget Ownership](docs/architecture/CONSTRUCTION-VARIATION-AND-BUDGET-BOUNDARY.md) for the ownership split between construction change orders, neutral project governance, `numou-budget`, and Finance.


The variation lifecycle now distinguishes **APPROVED** from **APPLIED**. Approval authorizes a proposed change; application is the separate action that makes it effective against construction baselines. See [M05.1 variation lifecycle hardening](docs/architecture/M05.1-VARIATION-LIFECYCLE-HARDENING.md). An application command and trusted-context handler now delegate to the atomic `ChangeOrderApplicationWorkflow` SPI; its required transaction, concurrency, snapshot and outbox guarantees are documented in [M05.4](docs/architecture/M05.4-TRANSACTIONAL-VARIATION-APPLICATION.md). The additive PostgreSQL effective-value/valuation ledger and transaction-bound persistence primitives are introduced in [M05.5](docs/architecture/M05.5-POSTGRES-VARIATION-PERSISTENCE.md). The transaction-scoped variation persistence primitives are exposed through `TransactionalCommandContext` and `PgTransactionalCommandRunner` when an optional factory is supplied (M05.6). Event-free rehydration factories for contracts, change orders and variation items preserve persisted identities and lifecycle state without replaying creation events (M05.7). M05.8 adds the tenant-scoped canonical aggregate schema and a transaction-bound PostgreSQL store for locked rehydration, inserts, and revision-checked contract/change-order state updates. The store accepts the command runner's connection and does not acquire its own. Transaction-context factory wiring, full application orchestration, and executed PostgreSQL concurrency/rollback integration tests remain follow-up work. See [M05.7](docs/architecture/M05.7-CONSTRUCTION-AGGREGATE-REHYDRATION.md) and [M05.8](docs/architecture/M05.8-CANONICAL-VARIATION-AGGREGATE-PERSISTENCE.md).


## Governance and Council integration

Construction consultancy supports configurable professional and governance reviews, including optional Sharia-based review where selected by the parties and applicable authority. The neutral Council/Review Authority vocabulary, separation of decision channels, evidence requirements, and integration boundaries are defined in [Governance and Council Review Integration](docs/architecture/COUNCIL-REVIEW-INTEGRATION.md). Conventional construction remains the default and does not require a Sharia profile.
