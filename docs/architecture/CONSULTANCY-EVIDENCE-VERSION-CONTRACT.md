# Consultancy evidence version integrity

**Milestone:** M1.5 contract foundation  
**Status:** SPI contract and validation tests added; end-to-end persistence and Document adapter remain incomplete.

## Ownership

- Numou Document owns document identity, metadata, immutable document versions, binary storage, scan state, and secure download authorization.
- Numou Construction owns the relationship between a consultancy deliverable revision and the exact document versions submitted as evidence.
- Construction must not copy document binaries, storage keys, signed URLs, or Document persistence models into its own database.

The current Document domain exposes a stable DocumentId, immutable DocumentVersionId, monotonically numbered versions, and a SHA-256 digest on each version. Its application repository resolves a document by both tenant ID and document ID. Construction consumes this through the new ConsultancyDocumentEvidencePort; it does not depend on Document's domain classes or private adapters.

## Contract added

ConsultancyDocumentEvidencePort.findExactVersion(tenantId, documentId, documentVersionId) resolves exactly the requested version in the trusted tenant scope.

A successful lookup returns ConsultancyDocumentEvidenceSnapshot containing:
- tenant ID;
- stable document ID;
- immutable document-version ID;
- version number;
- SHA-256 digest.

The snapshot validates required identifiers, positive version number, and a 64-character hexadecimal SHA-256 digest. The resolver must return empty when the exact document/version pair is absent. It must never silently substitute the latest version.

## Required end-to-end behavior

1. Resolve tenant and actor from trusted application context; do not accept caller-provided tenant identity as authorization.
2. Authorize the actor for the target consultancy deliverable before linking evidence, including idempotent replays.
3. Resolve the exact document version through the Document-owned tenant-scoped contract.
4. Persist the evidence relationship against (tenant, deliverable, deliverable_revision, document, document_version) in Construction.
5. Attachments to an already submitted or accepted revision are immutable. A change after rejection must be attached to the newly created deliverable revision; accepted revision evidence is never rewritten.
6. Append the evidence snapshot to the revision's immutable history and write any integration event in the same Construction transaction.
7. To read/download evidence, delegate to Document's supported download handler. Construction must not expose storage keys or bypass tenant authorization and the exact-version clean-scan gate.

## Persistence design constraints

The intended Construction-owned evidence association is append-only and tenant-scoped. Its uniqueness boundary must prevent duplicate links for the same deliverable revision and exact document version while allowing the same Document version to be referenced by different deliverables or revisions.

Before adding its migration, inspect the current deliverable/history constraints and migration baseline. The association must reference a real deliverable revision, not merely the mutable current aggregate. Do not invent a foreign key against an assumed composite key. If the current schema cannot identify a deliverable revision durably, add that revision identity first in a separate compatible migration.

The current ConsultancyDeliverableHistoryEntry does not yet snapshot evidence references. The SPI work in this change is therefore not represented as complete evidence immutability.

## Verification required before M1.5 exit

- Document adapter contract test: exact tenant/document/version lookup, absent version, cross-tenant ID, and never-fallback-to-latest behavior.
- Construction application tests: authorized attach, unauthorized attach, replay re-authorization, and stale revision rejection.
- PostgreSQL tests: revision-scoped append-only links, duplicate prevention, accepted-revision immutability, tenant isolation, and rollback with history/outbox.
- Integration test: accepted evidence remains resolvable by exact immutable version ID even after a newer Document version is created.
- Download test: Construction delegates to Document's download handler and does not read storage keys or bypass scan status.

No Document artifact dependency, adapter implementation, persistence migration, or end-to-end test is claimed by this contract-only slice.
