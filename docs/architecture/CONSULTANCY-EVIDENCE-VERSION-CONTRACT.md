# Consultancy evidence version integrity

**Milestone:** M1.5  
**Status:** Exact deliverable-revision pinning is implemented in the evidence saga and Document link adapter. Immutable history snapshots and end-to-end PostgreSQL verification remain open.

## Ownership

- Numou Document owns document identity, metadata, immutable document versions, binary storage, scan state, secure download authorization, and document-link persistence.
- Numou Construction owns consultancy deliverable lifecycle, authorization, and the decision about which deliverable revision receives an evidence relationship.
- Construction must not copy document binaries, storage keys, signed URLs, Document persistence models, or Document tables into its own database.

Document's DocumentLink contract supports both documentVersionId and aggregateRevision. Its PostgreSQL adapter persists the revision and enforces idempotency at the exact aggregate revision. Construction uses the public DocumentLinkRepository application port.

## Implemented revision-pinning behavior

1. ConsultancyEvidenceOperation stores a positive deliverableRevision alongside the document and immutable document-version identifiers.
2. The evidence processor re-authorizes the requested deliverable revision before making the cross-capability write. The authorization adapter must verify that the requested revision is still eligible for attachment; it must not authorize by deliverable ID alone.
3. ConsultancyEvidenceLinkStore.attach requires the exact deliverable revision.
4. DocumentConsultancyEvidenceLinkStore creates a Document-owned link with both the exact document version and aggregate revision.
5. The returned Document link is checked against the requested deliverable ID, deliverable revision, document ID, document version, relationship, and actor before the saga is marked linked.
6. Link reads omit legacy relationships that have no aggregate revision; callers cannot accidentally present an unpinned historical link as revision-specific evidence.
7. A forward-only Construction migration adds the revision to durable saga operations. It backfills from the latest immutable deliverable-history entry strictly before the operation creation time. It aborts if any operation cannot be reconciled (including timestamp ties); it never guesses from the mutable current deliverable row.

The migration must be rehearsed against a copy of production data. Existing operations with no matching history need manual reconciliation before it can proceed.

## Still required before M1.5 exit

- Include the exact evidence link snapshot in immutable Construction deliverable history at submission and acceptance.
- Prove accepted revision evidence cannot be added, replaced, or removed, including delayed/retried saga operations.
- Ensure the host authorization implementation checks current persisted revision and eligible lifecycle status, not merely party membership.
- Add Document adapter contract tests for same-tenant exact version, cross-tenant access, absent version, and no fallback to latest.
- Add PostgreSQL tests for revision-pinned idempotency, stale revision rejection, accepted-revision immutability, tenant isolation, and migration backfill/abort behavior.
- Test that evidence download delegates to Document's supported authorization and clean-scan path.

## Important boundaries

- The Construction evidence operation is a durable saga; the Document link write is not in the same PostgreSQL transaction. Partial failure is handled by idempotent retry and lease fencing, not by claiming cross-capability atomicity.
- The earlier ConsultancyDocumentEvidencePort snapshot contract is not yet wired into this link path. The current link identity is based on Document's immutable DocumentVersionId; no digest is copied into Construction.
- Document owns the link record. Construction does not create a duplicate evidence-link table.
- This work does not expose storage keys or document bytes.

## Verification status

Application test source has been updated to assert revision propagation and mismatch detection. No Maven compilation, unit-test execution, PostgreSQL integration run, or CI pass is claimed until a workflow run reports success.
