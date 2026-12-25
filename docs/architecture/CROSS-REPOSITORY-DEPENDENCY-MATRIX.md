# Cross-repository dependency and publication matrix

**Audit date:** 2026-12-09  
**Construction baseline:** `main` before this milestone  
**Version under review:** `0.1.0-SNAPSHOT`

This matrix distinguishes four different facts:

1. A coordinate is declared in a Construction POM.
2. A source repository and owning capability can be identified.
3. The source repository contains the expected Maven module/POM.
4. The artifact is actually published and resolvable by an external Maven consumer.

Only the first three can be partially established from repository source inspection. **No GitHub Packages artifact was downloaded or resolved in a clean external consumer during this audit.** Therefore no Numou artifact below is marked as published/consumer-verified.

## Direct Numou dependencies declared by Construction

| Maven coordinate | Consuming module | Intended owner | Repository/source evidence | Published and externally resolvable? | Action / status |
|---|---|---|---|---|---|
| `tech.kayys.numou:numou-foundation:0.1.0-SNAPSHOT` | domain, SPI | Numou Core / Foundation | Core `core/bom/pom.xml` manages this coordinate; shared parent exists at `core/parent/pom.xml` | Not verified | Core must publish artifact and consumer smoke test must resolve it |
| `tech.kayys.numou:numou-foundation-application:0.1.0-SNAPSHOT` | application | Numou Core / Foundation | Listed in Core platform BOM | Not verified | Same Core publication gate |
| `tech.kayys.numou:numou-foundation-adapter:0.1.0-SNAPSHOT` | adapter | Numou Core / Foundation | Listed in Core platform BOM | Not verified | Same Core publication gate |
| `tech.kayys.numou:numou-project-domain:0.1.0-SNAPSHOT` | domain, SPI, application | Numou Project | `andalus-ai/numou-project` exists but its repository metadata reports size 0; no Maven POM could be read | No source artifact verified | Blocked: populate/publish Project contract or remove the dependency only after code-level migration |
| `tech.kayys.numou:numou-quantity-domain:0.1.0-SNAPSHOT` | domain | Numou Quantity | `andalus-ai/numou-quantity` exists but is empty; no POM/module could be read | No source artifact verified | Blocked: populate/publish Quantity contract or replace with an approved Core-owned contract |
| `tech.kayys.numou:numou-scope-domain:0.1.0-SNAPSHOT` | application | Numou Scope | README points to `andalus-ai/numou-scope`; repository lookup returned 404 and organization repository search found no matching repository | No source artifact verified | Blocked: establish the canonical Scope repository and publish contract |
| `tech.kayys.numou:numou-scope-spi:0.1.0-SNAPSHOT` | application | Numou Scope | Same repository evidence as Scope domain | No source artifact verified | Blocked: establish canonical Scope repository and publish SPI |
| `tech.kayys.numou:numou-scope-postgres-adapter:0.1.0-SNAPSHOT` | adapter | Numou Scope | Same repository evidence as Scope domain | No source artifact verified | Blocked: establish canonical Scope repository and publish adapter; verify whether Construction should own this persistence integration instead |
| `tech.kayys.numou:numou-document:0.1.0-SNAPSHOT` | adapter | Numou Document | `andalus-ai/numou-document` contains `document/numou-document/pom.xml` with this artifactId | Not verified | Publish domain artifact and verify external consumer resolution |
| `tech.kayys.numou:numou-document-application:0.1.0-SNAPSHOT` | adapter | Numou Document | `document/numou-document-application/pom.xml` declares this artifactId and depends on Document + Foundation Application | Not verified | Publish application artifact and verify external consumer resolution |

## Maven parent POMs required by dependency metadata

These are not ordinary runtime dependencies, but Maven must be able to resolve parent POMs referenced by the published dependency POMs.

| Parent coordinate | Needed by | Evidence | Publication status |
|---|---|---|---|
| `tech.kayys.numou:numou-parent:0.1.0-SNAPSHOT` | Construction root and Construction BOM | Core `core/parent/pom.xml` declares this canonical parent; Construction now adopts it with empty `relativePath` | GitHub Packages deployment destination is configured in Core parent; actual publication and consumer resolution are not verified |
| `tech.kayys.numou:numou-document-modules:0.1.0-SNAPSHOT` | Document domain and application artifact POMs | Document `document/pom.xml` declares this aggregator/parent; child POMs inherit from it | Not verified |
| `tech.kayys.numou:numou-framework:0.1.0-SNAPSHOT` | Document modules aggregator | Document `document/pom.xml` inherits this parent; Document README says its build consumes Core framework artifacts | Not verified in this audit; Core's canonical parent is now `numou-parent`, but this does not prove the legacy framework POM is published |

The Document README describes a split reactor and states that its adapter remains outside the green baseline until Identity publishes `numou-identity-adapter`. Construction consumes only Document domain/application coordinates, not the Document adapter, so that adapter-specific Identity blocker is not a direct Construction dependency. The Document parent-POM chain remains a consumer-resolution prerequisite.

## External libraries

| Coordinates | Consuming module | Version source | Status |
|---|---|---|---|
| `io.smallrye.reactive:mutiny` | SPI, application, adapter | Quarkus platform BOM imported by `numou-parent` | Version managed by platform BOM; not a Numou cross-repository artifact |
| `io.quarkus:quarkus-reactive-pg-client`, `quarkus-arc`, `quarkus-junit5` | adapter | Quarkus platform BOM imported by `numou-parent` | Version managed by platform BOM |
| `org.junit.jupiter:junit-jupiter` | module tests | JUnit BOM imported by `numou-parent` | Version managed by parent |
| `org.assertj:assertj-core` | module tests | `assertj.version` in `numou-parent` | Version managed by parent |

## Findings and release gates

1. The pre-audit Construction root POM inherited from `numou-framework` via `../core/framework/pom.xml`. That path is not valid for an independent checkout. This milestone changes the Construction root and BOM to the canonical Core `numou-parent` coordinate and removes the relative path.
2. The previous Construction BOM reused the platform artifactId `numou-bom`. This milestone renames it to `numou-construction-bom`, narrows it to Construction-owned artifacts and direct declared Numou dependencies, and includes it in the reactor.
3. The Project and Quantity repositories exist but are empty at audit time. The Scope repository referenced by Construction documentation could not be found. These are source/ownership blockers, not Maven version-alignment problems.
4. Document source modules are present, but its parent POM chain and artifact publication are not verified. The Document adapter's Identity dependency is a separate Document release gate.
5. Core's shared parent configures GitHub Packages deployment to `https://maven.pkg.github.com/andalus-ai/numu`. A deployment destination does not prove that any artifact has been published or that a consuming build has read access.

### Required next gates

- Populate and publish Project, Quantity, and Scope public contracts, or approve and implement a different ownership/dependency design.
- Publish Core parent, platform BOM, and Foundation artifacts with immutable release coordinates.
- Publish Document's module parent POM and domain/application artifacts; ensure the full parent chain is available to consumers.
- Add a clean consumer fixture that imports `numou-construction-bom`, resolves every managed direct dependency, and compiles against only published artifacts.
- Only after that fixture passes, expand CI from Maven model validation to full compile, hermetic tests, and provisioned PostgreSQL integration tests.

**Do not interpret BOM entries as proof of artifact existence or publication.**


## Project ownership reconciliation — 2026-12-25

This section updates the historical Project-repository availability observation above. It preserves the December 9 audit as historical evidence and does not claim artifact publication.

The current `andalus-ai/numou-project` default branch contains a Maven reactor with `project-domain`, `project-application`, `project-spi` and `project-adapter` modules. The root artifact is `numou-project`. Its README is a placeholder. Its root POM inherits `tech.kayys.numou:numou-framework:0.1.0-SNAPSHOT` through `../core/framework/pom.xml`. This proves source/POM presence only, not artifact publication, external consumer resolution, API completeness or runtime readiness.

Ownership is now clarified:

- **Project:** neutral project lifecycle, generic work/task/WBS, phases, milestones, dependencies, scheduling, portfolio, generic resource assignments, risk/governance and reporting contracts.
- **Construction:** BOQ, quantity surveying, measurement evidence, site execution, construction contracts, variations, claims, progress certification, retention, construction quality/HSE and handover.
- **IT:** software/IT delivery and ITSM, including backlogs, sprints, releases, deployments, incidents, problems, service requests and change management.
- **Canonical shared owners:** Finance, Document, Workforce, Asset, Identity and Security.

Construction consumes Project public contracts; Project must never depend on Construction. Construction-specific WBS, evidence and commercial invariants remain in Construction.

### Required follow-up

1. Re-audit each Project coordinate declared by Construction against current Project module POMs.
2. Compare Java packages, aggregates, handlers, ports, adapters, migrations, events and tests; classify each as Project, Construction, IT, another canonical owner or duplicate.
3. Verify parent-POM availability and dependency resolution in a clean external Maven consumer.
4. Do not remove or replace Construction code until call sites, persisted data and migration/compatibility implications are understood.
5. Keep source presence and artifact publication as separate release gates.
