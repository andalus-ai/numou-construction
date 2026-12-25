package tech.kayys.numou.construction.spi.consultancy;

import java.util.Locale;
import java.util.Objects;

/**
 * Tenant-scoped identity of one immutable Document version used as consultancy
 * evidence. This contract intentionally contains no storage key, download URL,
 * binary content, or Document implementation type.
 */
public record ConsultancyDocumentEvidenceSnapshot(
        String tenantId,
        String documentId,
        String documentVersionId,
        int versionNumber,
        String sha256Hash) {

    public ConsultancyDocumentEvidenceSnapshot {
        tenantId = requireText(tenantId, "tenantId");
        documentId = requireText(documentId, "documentId");
        documentVersionId = requireText(documentVersionId, "documentVersionId");
        if (versionNumber < 1) {
            throw new IllegalArgumentException("versionNumber must be positive");
        }
        sha256Hash = requireText(sha256Hash, "sha256Hash").toLowerCase(Locale.ROOT);
        if (!sha256Hash.matches("[0-9a-f]{64}")) {
            throw new IllegalArgumentException("sha256Hash must be a 64-character SHA-256 hex digest");
        }
    }

    private static String requireText(String value, String field) {
        Objects.requireNonNull(value, field + " is required");
        if (value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
        return value.trim();
    }
}
