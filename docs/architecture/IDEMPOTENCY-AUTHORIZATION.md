# Authorization and idempotent command execution

## Security invariant

An idempotency key is a replay identifier, not an authorization credential. A caller must be authorized for the requested operation every time the command is submitted, including when the key resolves to a completed response.

For resource commands, authorization must be derived from the tenant-scoped persisted resource (for example, its client and consultant organizations), not from organization IDs supplied by the request.

## Required execution order

Security-sensitive application commands use:

```java
idempotency.executeAuthorized(
    tenantId,
    idempotencyKey,
    operation,
    requestFingerprint,
    now,
    Receipt.class,
    tx -> loadResourceAndAuthorize(tx, command),
    tx -> loadResourceAndApplyCommand(tx, command));
```

The executor runs the authorization callback inside the same transaction and **before** reserving or replaying the idempotency key. This means authorization is evaluated for:

- a new command;
- a completed matching replay;
- a command currently in progress;
- a reused key with a different request fingerprint.

If authorization fails, the executor does not inspect or return the stored response and does not execute the mutation.

The mutation callback must still use tenant-scoped conditional writes / compare-and-set semantics. The preflight authorization read is not a replacement for concurrency control.

## Compatibility API

`execute(...)` remains available for commands that genuinely have no authorization requirement. It delegates to `executeAuthorized(...)` with a no-op authorization callback.

Do not use `execute(...)` for a command whose mutation callback performs authorization: completed replays do not execute that mutation callback. Migrate such commands to `executeAuthorized(...)`.

## Consultancy adoption

The following consultancy write handlers use the authorized entry point:

- Create engagement: authorize the tenant actor for the client organization.
- Change engagement: resolve the tenant-scoped engagement, then authorize against the consultant organization for proposal actions and the client organization for activation/completion/cancellation.
- Create deliverable: resolve the tenant-scoped engagement, require it to be active, then authorize the consultant organization.
- Change deliverable: resolve the tenant-scoped deliverable, then authorize the consultant organization for submit/revise and client organization for accept/reject.

Deliverable-history reads already authorize every request and do not use idempotent replay.

## Testing requirements

- A completed matching key must still invoke authorization.
- A denied authorization must prevent both key reservation/replay and mutation.
- A successful replay must return the stored response without executing the mutation callback.
- Database integration tests should additionally verify tenant-scoped resource lookup and transactional rollback behavior.
