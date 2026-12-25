package tech.kayys.numou.construction.spi.consultancy;

import io.smallrye.mutiny.Uni;

import java.util.Optional;

/**
 * Read-only integration boundary to the Numou Document capability.
 *
 * <p>Implementations must resolve the requested immutable version inside the
 * supplied trusted tenant scope. They must never substitute the latest version
 * when the requested version is absent. A missing document or version is
 * represented as {@link Optional#empty()}.</p>
 *
 * <p>The Document adapter should use its tenant-scoped public repository
 * contract and match {@code documentVersionId} against the aggregate's
 * immutable version identities. It must not expose storage keys or bypass
 * Document's own download authorization and clean-scan checks.</p>
 */
public interface ConsultancyDocumentEvidencePort {

    Uni<Optional<ConsultancyDocumentEvidenceSnapshot>> findExactVersion(
            String tenantId,
            String documentId,
            String documentVersionId);
}
