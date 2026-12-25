package tech.kayys.numou.construction.application.project;

import java.util.UUID;

/**
 * Supplies canonical tenant and actor identifiers from verified runtime
 * authentication/membership context. Implementations must not read raw
 * tenant or actor IDs from untrusted command payloads.
 */
public interface TrustedProjectExecutionContext {
    UUID tenantId();
    UUID actorId();
}
