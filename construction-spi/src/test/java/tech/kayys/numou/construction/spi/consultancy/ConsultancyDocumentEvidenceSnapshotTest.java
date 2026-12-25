package tech.kayys.numou.construction.spi.consultancy;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ConsultancyDocumentEvidenceSnapshotTest {
    private static final String HASH = "a".repeat(64);

    @Test
    void acceptsTenantScopedImmutableVersionIdentity() {
        var snapshot = new ConsultancyDocumentEvidenceSnapshot(
                "tenant-a", "document-1", "version-7", 7, HASH.toUpperCase());
        assertEquals("tenant-a", snapshot.tenantId());
        assertEquals("document-1", snapshot.documentId());
        assertEquals("version-7", snapshot.documentVersionId());
        assertEquals(7, snapshot.versionNumber());
        assertEquals(HASH, snapshot.sha256Hash());
    }

    @Test
    void rejectsMissingTenantOrDocumentVersionIdentity() {
        assertThrows(NullPointerException.class,
                () -> new ConsultancyDocumentEvidenceSnapshot(null, "doc", "ver", 1, HASH));
        assertThrows(IllegalArgumentException.class,
                () -> new ConsultancyDocumentEvidenceSnapshot("tenant", " ", "ver", 1, HASH));
        assertThrows(IllegalArgumentException.class,
                () -> new ConsultancyDocumentEvidenceSnapshot("tenant", "doc", " ", 1, HASH));
    }

    @Test
    void rejectsNonPositiveVersionAndInvalidDigest() {
        assertThrows(IllegalArgumentException.class,
                () -> new ConsultancyDocumentEvidenceSnapshot("tenant", "doc", "ver", 0, HASH));
        assertThrows(IllegalArgumentException.class,
                () -> new ConsultancyDocumentEvidenceSnapshot("tenant", "doc", "ver", 1, "not-a-hash"));
    }
}
