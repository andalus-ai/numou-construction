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
| `numou-framework` / shared platform BOM | Numou Core | Parent build conventions and platform-wide dependency alignment |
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

1. The shared platform parent and platform BOM own platform-wide plugin,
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
6. Keep the shared parent relative path change blocked until the platform parent
   and BOM are published and a clean checkout resolves them from the configured
   artifact repository. Never rely on a sibling checkout in CI.

## Known extraction blocker

The root POM still references `../core/framework/pom.xml`. This is a legacy
workspace-relative parent path and prevents a clean checkout of this repository
from being a self-contained Maven build. The Construction BOM is now correctly
named and included in the reactor, but this change does **not** claim to fix
the parent-resolution blocker.

The next build milestone must:
- confirm the canonical shared parent/BOM coordinates and repository URL;
- verify that the required platform artifacts are actually published;
- remove the relative parent path only after clean-checkout resolution succeeds;
- run `mvn -B -ntp -DskipTests validate` and the full unit suite;
- run the opt-in PostgreSQL integration profile against a migrated test database.

## Release gates

- The root reactor includes all Construction modules and the Construction BOM.
- The BOM contains no unrelated platform catalog.
- A clean checkout can resolve parent, BOM and every direct dependency.
- Unit tests pass without Docker or an externally provisioned database.
- PostgreSQL integration tests run only in the explicit integration profile.
- Published POMs are inspected to ensure no workspace-relative paths leak into
  consumer metadata.
