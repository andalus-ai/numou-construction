# Numou Construction

Construction-industry capabilities for the Numou platform: construction project delivery, consultancy engagements, site execution, commercial controls, evidence, and contract administration.

This repository is an independently maintained capability extracted from [Numou Core](https://github.com/andalus-ai/numu). It is intended to be reusable in a standalone application, a modular monolith, or a distributed deployment. Deployment topology must not change construction business invariants.

> **Migration status:** extraction and hardening are ongoing. The presence of modules or adapters in this repository does not by itself establish that the repository builds independently, that all dependencies are published, or that production integration is complete. See [the M0 audit and roadmap](docs/architecture/ROADMAP.md).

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
| Generic scope breakdown and quantity semantics | [Numou Scope](https://github.com/andalus-ai/numou-scope) and [Numou Quantity](https://github.com/andalus-ai/numou-quantity), subject to published contract/version verification |
| Document storage and document lifecycle | [Numou Document](https://github.com/andalus-ai/numou-document) |
| Accounting, money, payment, billing and settlement | [Numou Finance](https://github.com/andalus-ai/numou-finance) |
| Procurement, inventory and warehouse | [Numou Supply Chain](https://github.com/andalus-ai/numou-supply-chain) |
| Workforce and worker lifecycle | [Numou Workforce](https://github.com/andalus-ai/numou-workforce) |
| Authentication and authorization policy | [Numou Security](https://github.com/andalus-ai/numou-security) |

The table describes intended ownership/integration, not proof that every referenced artifact is already published or consumed. Construction must depend on released public contracts, never another capability's private persistence model or internal classes.

## Architecture

The current Maven layout separates:

- `construction-domain`: construction business invariants and domain model.
- `construction-spi`: ports and provider contracts.
- `construction-application`: use cases and orchestration.
- `construction-adapter`: persistence and infrastructure adapters.
- `bom`: dependency version alignment (publication and reactor inclusion require verification).

The intended dependency direction is inward: adapters implement ports; application coordinates domain behavior; domain remains independent of frameworks, databases, brokers, and transport protocols.

## Build and verification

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
