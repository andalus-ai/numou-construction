# Maven dependency ownership

## Purpose

This document is the source-of-truth boundary for Maven coordinates consumed by
this repository. The Construction BOM is deliberately capability-scoped; it is
not a second copy of the platform BOM.

## Artifact ownership

| Coordinate | Owner | Usage |
| --- | --- | --- |
| `numou-construction-domain` | this repository | Construction aggregates, policies and domain model |
| `numou-construction-spi` | this repository | Construction ports and service-provider contracts |
| `numou-construction-application` | this repository | Use cases and application orchestration |
| `numou-construction-adapter` | this repository | PostgreSQL, document and runtime adapters |
| `numou-construction-bom` | this repository | Version alignment for the four artifacts above and direct Numou dependencies |
| `numou-parent` / `numou-bom` | Numou Core | Parent build conventions and platform-wide dependency alignment |
| `numou-foundation`, `numou-foundation-application`, `numou-foundation-adapter` | Foundation capability | Shared primitives and runtime adapters |
| `numou-quantity-domain` | Quantity capability | Reusable quantity/value semantics |
| `numou-project-domain` | Project capability | Project aggregate and shared project concepts |
| `numou-scope-domain`, `numou-scope-spi`, `numou-scope-postgres-adapter` | Scope capability | Scope/BOQ supporting capability |
| `numou-document`, `numou-document-application` | Document capability | Document lifecycle/application integration |

## Module dependency graph

- `construction-domain` -> foundation, quantity-domain, project-domain.
- `construction-spi` -> construction-domain, foundation, project-domain.
- `construction-application` -> construction-domain, construction-spi,
  project-domain, foundation-application, scope-domain, scope-spi.
- `construction-adapter` -> construction-domain, construction-spi,
  construction-application, document, document-application,
  foundation-adapter, scope-postgres-adapter, Mutiny and Quarkus PostgreSQL/CDI APIs.

The intended direction remains domain -> ports -> application -> adapters.
Domain modules must not acquire Quarkus, PostgreSQL, Document adapter, or other
infrastructure dependencies.

## Versioning and BOM rules

1. The shared `numou-parent` and platform `numou-bom` in Numou Core own platform-wide plugin,
   dependency, Java, Quarkus and test-library versions.
2. `numou-construction-bom` manages only Construction artifacts and the direct
   Numou capability coordinates that Construction publishes/consumes.
3. Do not add unrelated CRM, Finance, Workforce, Inventory, POS, or other
   platform modules to this BOM merely because they exist in Numou Core.
4. Cross-capability integration must use the owning capability's published
   artifact/API. Do not copy domain classes into Construction.
5. All Numou capability coordinates currently follow the platform release
   version. If capability releases become independently versioned, replace
   `${project.version}` with the version property exported by the platform BOM.
6. Keep `relativePath` empty for the shared parent; never point to a sibling Core checkout.
   External package resolution remains a release gate and must be proven with a
   clean consumer before declaring the capability independently consumable.

## Shared parent and package-resolution status

The canonical shared parent is `tech.kayys.numou:numou-parent:0.1.0-SNAPSHOT`
from `andalus-ai/numu/core/parent/pom.xml`. Its distribution repository is
GitHub Packages at `https://maven.pkg.github.com/andalus-ai/numu`. The platform
BOM is `tech.kayys.numou:numou-bom:0.1.0-SNAPSHOT`, owned by
`andalus-ai/numu/core/bom`.

The Construction root POM and Construction BOM now use the shared parent
coordinate with an empty `relativePath`; neither depends on a sibling checkout.
The Construction Maven-model workflow checks out Numou Core and installs the
canonical parent into the CI runner's isolated Maven cache before validating
the Construction reactor.

**External package resolution remains unverified.** The Core repository currently
has no GitHub Releases returned by the repository API (tags were not verified), and no successful
consumer resolution from GitHub Packages was established in this milestone.
Do not interpret the CI bootstrap as proof that the parent, platform BOM, or
Construction dependencies are published. The shared parent POM configures GitHub Packages as its deployment destination
through `distributionManagement`; that alone does not add a dependency repository
to a consumer. Consumers must configure the GitHub Packages repository URL and
Maven credentials for server id `github` in their Maven settings.

The next release milestone must:
- publish the shared parent and platform BOM to GitHub Packages;
- publish every direct cross-repository artifact required by Construction;
- resolve a clean external consumer using only published artifacts and no local
  Core checkout or manually pre-installed POMs;
- run `mvn -B -ntp validate`, compile and the complete hermetic unit suite;
- run the opt-in PostgreSQL integration profile against a migrated test database;
- inspect deployed POM metadata to ensure no workspace-relative paths leak.

## Release gates

- The root reactor includes all Construction modules and the Construction BOM.
- The BOM contains no unrelated platform catalog.
- A clean checkout can resolve parent, BOM and every direct dependency.
- Unit tests pass without Docker or an externally provisioned database.
- PostgreSQL integration tests run only in the explicit integration profile.
- Published POMs are inspected to ensure no workspace-relative paths leak into
  consumer metadata.
