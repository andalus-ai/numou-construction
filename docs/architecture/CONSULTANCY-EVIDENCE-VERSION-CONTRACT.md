# Consultancy evidence version integrity

**Milestone:** M1.5  
**Status:** Exact deliverable-revision pinning is implemented. The first lifecycle freeze gate is implemented: evidence enqueue and submission serialize on the tenant-scoped deliverable row, and submission fails closed until every operation is reconciled as `LINKED`, including terminal failures. Exact history snapshots and PostgreSQL execution/CI verification remain open.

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

## Implemented lifecycle freeze gate

- New evidence intent is created inside a PostgreSQL transaction. The store first returns an existing matching idempotency replay; otherwise it locks the tenant-scoped deliverable row and requires the exact current revision in `DRAFT` before inserting the operation.
- Submission locks that same deliverable row, then checks unresolved operations in a subsequent SQL statement so the check uses a fresh READ COMMITTED snapshot after lock contention. It refuses submission while any operation for the revision is not `LINKED`, including terminal failures. Terminal operations must be recovered through the authorized admin flow and reconciled before submission.
- Worker claim/lease renewal does not clear the unresolved operation status. Expired leases, retryable failures, and terminal failures therefore continue to block submission until authorized recovery and a successful Document write are reconciled.
- PostgreSQL integration test source covers pending, retryable, and terminal barriers, successful reconciliation, and enqueue rejection after submission. It has not yet been executed.

## Remaining lifecycle freeze protocol

A pre-write authorization check is necessary but insufficient because Document and Construction do not share a transaction. A worker can pass authorization and race with submission before the Document link is persisted. New operation enqueue and lifecycle submission serialize using the tenant-scoped Construction deliverable row lock. Worker claim/fence retains the durable unresolved status on the operation row; it does not clear or hide the marker from the submit check.

The normative protocol and acceptance tests are in [ADR-0002](ADR-0002-consultancy-evidence-freeze.md). In particular:

- Evidence enqueue verifies the exact current revision and `DRAFT` state while holding the deliverable lock.
- Worker claim/lease transitions retain `PENDING` or `RETRYABLE_FAILURE` until the remote Document write is reconciled, including after worker lease expiry.
- Submission must fail closed while any operation is pending, in-flight, or unreconciled.
- Only after the barrier passes may the lifecycle transaction snapshot exact Document link IDs and immutable Document version IDs into append-only Construction history.
- Attachment is forbidden after submission. Acceptance records the same exact evidence identities that were reviewed.

Do not implement the snapshot as an uncoordinated `findByDeliverable` call immediately before submission; that has a race with delayed workers.

## Still required before M1.5 exit

- Extend recovery tests for worker crash after Document save, lease expiry, and stale fencing tokens; verify terminal failures are visible and safely reconciled.
- Include exact evidence link snapshots in immutable Construction deliverable history at submission and acceptance.
- Prove accepted revision evidence cannot be added, replaced, or removed, including delayed/retried saga operations.
- Verify the host authorization adapter checks current persisted revision, `DRAFT` state, tenant and actor membership, and the operation fencing token.
- Add Document adapter contract tests for same-tenant exact version, cross-tenant access, absent version, and no fallback to latest.
- Add PostgreSQL tests for revision-pinned idempotency, stale revision rejection, accepted-revision immutability, tenant isolation, and migration backfill/abort behavior.
- Test that evidence download delegates to Document's supported authorization and clean-scan path.

## Important boundaries

- The Construction evidence operation is a durable saga; the Document link write is not in the same PostgreSQL transaction. Partial failure is handled by idempotent retry and lease fencing, not by claiming cross-capability atomicity.
- The earlier ConsultancyDocumentEvidencePort snapshot contract is not yet wired into this link path. The current link identity is based on Document's immutable DocumentVersionId; no digest is copied into Construction.
- Document owns the link record. Construction does not create a duplicate evidence-link table.
- This work does not expose storage keys or document bytes.

## Verification status

Application test source has been updated to assert revision propagation and mismatch detection. PostgreSQL integration test source now covers the enqueue/submit barrier, but no Maven compilation, unit-test execution, PostgreSQL integration run, migration execution, or CI pass is claimed until a workflow run reports success.
