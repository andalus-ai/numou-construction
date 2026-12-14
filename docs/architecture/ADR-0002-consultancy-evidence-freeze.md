# ADR-0002: Freeze consultancy evidence before deliverable submission

- **Status:** Proposed; pending review
- **Date:** 2026-12-14
- **Scope:** Consultancy deliverable evidence operations owned by Numou Construction, with immutable link persistence owned by Numou Document

## Context

Construction stores durable evidence operations and delegates immutable document-link persistence to Document. The evidence worker re-authorizes the requested deliverable revision before writing the Document link. The two capabilities do not share a database transaction.

A read-then-write authorization check alone is not sufficient. A worker can pass authorization while a deliverable is still a draft, then race with a submission transaction and complete the Document write after the submission history snapshot was captured. A retry can create the same race if the operation is not fenced.

The existing deliverable history is append-only, but it currently stores lifecycle fields only. It does not store the exact Document link set reviewed at submission or acceptance. The current repository also defines authorization as an application port; no concrete host authorization adapter is present here to prove lifecycle enforcement.

## Decision

Do not implement evidence snapshots as a best-effort read of Document links during a lifecycle transition. First serialize attachment and lifecycle transitions through Construction-owned durable operation state.

### Required operation protocol

1. **Enqueue (implemented):** In one Construction database transaction, first resolve an existing idempotency replay, then lock the tenant-scoped deliverable row, verify the requested revision is current and status is `DRAFT`, and insert the idempotent evidence operation. The row lock serializes new intent with submission.
2. **Claim/fence:** A worker claims and fences the operation row. The durable operation remains `PENDING` while claimed and remains `RETRYABLE_FAILURE` after a retryable failure; both states remain visible to the submit barrier regardless of lease expiry. Claim does not need to take the deliverable lock because it does not remove the unresolved marker. An expired worker lease must not make an operation invisible while its remote write may still be in progress.
3. **Authorize immediately before write:** Verify tenant, actor, party membership, exact deliverable revision, `DRAFT` status, operation identity, and current fencing token. Stale revisions and non-draft states are terminal authorization failures.
4. **Write to Document:** Use Document's public link repository with immutable Document version and exact Construction revision. Do not copy binaries, storage keys, or signed URLs.
5. **Reconcile:** Verify the returned Document link identity and mark the operation linked in Construction. If the worker crashes after the remote write, retry the same idempotent request and reconcile the existing link; do not create a second relationship.
6. **Submit barrier (implemented):** The Construction submit transaction locks the same tenant-scoped deliverable row in a separate SQL statement, then checks unresolved operations in a subsequent statement (fresh READ COMMITTED snapshot), and refuses to submit while any evidence operation for that revision is not `LINKED`. This deliberately includes `PENDING`, `RETRYABLE_FAILURE`, and `TERMINAL_FAILURE`: terminal failures must first be recovered by the authorized operations-admin flow and then reconciled to a linked result. They are never silently omitted from the evidence set.
7. **Snapshot:** After the barrier passes, read the Document-owned immutable links for the exact deliverable revision and append them to the Construction `SUBMITTED` history entry in the same Construction transaction as the lifecycle transition and outbox event.
8. **Accept:** Append the same exact evidence identities to the `ACCEPTED` history entry. Acceptance must not query "latest document version"; it records the link IDs and immutable Document version IDs that were actually reviewed.
9. **After submission:** No new evidence attachment is permitted for that deliverable revision. Rejection followed by revision creates a new draft revision and new evidence set; it must not mutate the prior submitted/rejected timeline.

### Required evidence snapshot fields

Each history snapshot item records only identity and audit metadata:

- Document link ID
- Document ID
- Immutable Document version ID
- Construction deliverable ID and revision
- Relationship label
- Actor who created the link
- Link creation timestamp

No binary, storage key, download URL, or document content is copied into Construction history. Document remains the owner of the link and content.

## Concurrency and failure requirements

- Enqueue and submit barrier/lifecycle transition serialize on the same tenant-scoped Construction deliverable row lock. Claim/fence updates the durable operation row without clearing its unresolved status; submit continues to see it.
- A worker must not release the in-flight marker until the remote write has been reconciled as linked or terminally failed.
- A lease timeout alone is not proof that a remote write did not happen. Recovery must repeat the same idempotent Document link request before clearing the in-flight state.
- Submission must fail closed if the operation store cannot prove that no in-flight or unreconciled operation remains.
- The Document link store must remain append-only and tenant-scoped. A successful retry must resolve to the same logical link identity.
- Construction history append, deliverable transition, and outbox event remain one local database transaction. The Document write remains a separate capability operation; do not claim distributed atomicity.

## Consequences

- Evidence history is complete at the exact submission/acceptance boundary.
- Delayed retries cannot silently attach evidence to a submitted or accepted revision.
- Submission may remain blocked while evidence operations are being reconciled or a terminal failure awaits authorized recovery. This is intentional and safer than accepting an incomplete or ambiguous evidence set.
- The first persistence gate is implemented in the Construction evidence operation store and transactional consultancy adapter, with PostgreSQL integration test source. Exact history snapshots, remote-write recovery tests, host authorization verification, and broader PostgreSQL/RLS coverage remain.
- The authorization port alone cannot provide this guarantee; the host adapter must implement the stated checks and the persistence protocol must provide the serialization barrier.

## Acceptance tests

1. Concurrent enqueue versus submit: exactly one wins; no operation can appear after the submit barrier passes.
2. In-flight worker versus submit: submit waits/fails until the worker is reconciled.
3. Worker crash after Document save but before Construction acknowledgement: retry resolves the same Document link, then submission snapshots it exactly once.
4. Stale revision retry after rejection/revision: terminal denial; no link is created for the new revision by an old operation.
5. Delayed retry after submission/acceptance: terminal denial; history snapshot remains unchanged.
6. Submit and accept snapshots contain the exact Document link IDs and immutable Document version IDs.
7. Tenant isolation, RLS, operation idempotency, lease fencing, rollback, and append-only history are verified against PostgreSQL using production-like roles.
