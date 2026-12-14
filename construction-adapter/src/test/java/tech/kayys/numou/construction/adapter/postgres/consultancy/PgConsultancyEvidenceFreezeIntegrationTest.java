package tech.kayys.numou.construction.adapter.postgres.consultancy;

import io.quarkus.test.junit.QuarkusTest;
import io.smallrye.mutiny.Uni;
import io.vertx.mutiny.pgclient.PgPool;
import io.vertx.mutiny.sqlclient.SqlConnection;
import io.vertx.mutiny.sqlclient.Tuple;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;
import tech.kayys.numou.construction.application.consultancy.ConsultancyEvidenceAccessDeniedException;
import tech.kayys.numou.construction.application.consultancy.ConsultancyEvidenceOperation;
import tech.kayys.numou.construction.application.consultancy.ConsultancyEvidenceOperationStore;
import tech.kayys.numou.construction.domain.consultancy.ConsultancyDeliverable;
import tech.kayys.numou.construction.domain.consultancy.ConsultancyDeliverableId;
import tech.kayys.numou.construction.domain.consultancy.ConsultancyEngagementId;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * PostgreSQL tests for the serialization boundary between evidence enqueue and
 * consultancy deliverable submission. Requires the repository migrations.
 */
@QuarkusTest
class PgConsultancyEvidenceFreezeIntegrationTest {
    @Inject PgPool pool;
    @Inject PgConsultancyEvidenceOperationStore operations;

    @Test
    void submissionFailsClosedWhileEvidenceOperationIsPendingAndSucceedsAfterLinkReconciliation() {
        Fixture fixture = seedDraft();
        Instant now = Instant.now();
        ConsultancyEvidenceOperation operation = pending(fixture, now);

        operations.createIfAbsent(operation).await().indefinitely();

        assertThrows(DefaultPgConsultancyOperationsFactory.ConcurrentConsultancyDeliverableUpdateException.class,
                () -> submit(fixture).await().indefinitely(),
                "a pending remote write must remain a submission barrier");

        var claims = operations.claimDue(fixture.tenantId(), now.plusSeconds(1),
                now.plusSeconds(121), 1, "freeze-it-worker").await().indefinitely();
        assertEquals(1, claims.size());
        assertTrue(operations.markLinked(claims.getFirst(), now.plusSeconds(2)).await().indefinitely());

        ConsultancyDeliverable submitted = submit(fixture).await().indefinitely();
        assertEquals(2, submitted.revision());
    }

    @Test
    void newEvidenceOperationIsRejectedAfterDeliverableSubmission() {
        Fixture fixture = seedDraft();
        submit(fixture).await().indefinitely();

        assertThrows(ConsultancyEvidenceAccessDeniedException.class,
                () -> operations.createIfAbsent(pending(fixture, Instant.now())).await().indefinitely());
    }

    private ConsultancyEvidenceOperation pending(Fixture fixture, Instant now) {
        return ConsultancyEvidenceOperation.pending(
                UUID.randomUUID(), fixture.tenantId(), "evidence-" + UUID.randomUUID(),
                fixture.deliverableId(), 1, UUID.randomUUID(), UUID.randomUUID(),
                "supporting-evidence", UUID.randomUUID(), fixture.consultantOrganizationId(), now);
    }

    private ConsultancyDeliverable submit(Fixture fixture) {
        return pool.withTransaction((SqlConnection connection) -> {
            var consultancy = new DefaultPgConsultancyOperationsFactory().create(connection);
            return consultancy.findDeliverable(fixture.tenantId(),
                            ConsultancyDeliverableId.of(fixture.deliverableId()))
                    .chain(found -> {
                        ConsultancyDeliverable deliverable = found.orElseThrow();
                        deliverable.submit();
                        return consultancy.updateDeliverable(fixture.tenantId(), deliverable);
                    });
        }).await().indefinitely();
    }

    private Fixture seedDraft() {
        String tenant = "evidence-freeze-" + UUID.randomUUID();
        UUID engagement = UUID.randomUUID();
        UUID deliverable = UUID.randomUUID();
        UUID client = UUID.randomUUID();
        UUID consultant = UUID.randomUUID();
        pool.preparedQuery("""
                INSERT INTO construction_consultancy_engagement
                    (tenant_id, engagement_id, project_id, client_organization_id,
                     consultant_organization_id, engagement_number, title, scope_statement,
                     scope_revision, status)
                VALUES ($1, $2, $3, $4, $5, $6, 'Test engagement', 'Test scope', 1, 'ACTIVE')
                """).execute(Tuple.of(tenant, engagement, UUID.randomUUID(), client, consultant,
                        "ENG-" + UUID.randomUUID())).await().indefinitely();
        pool.preparedQuery("""
                INSERT INTO construction_consultancy_deliverable
                    (tenant_id, deliverable_id, engagement_id, client_organization_id,
                     consultant_organization_id, code, title, description, revision, status)
                VALUES ($1, $2, $3, $4, $5, $6, 'Test deliverable', 'Test description', 1, 'DRAFT')
                """).execute(Tuple.of(tenant, deliverable, engagement, client, consultant,
                        "DEL-" + UUID.randomUUID())).await().indefinitely();
        return new Fixture(tenant, engagement, deliverable, client, consultant);
    }

    private record Fixture(String tenantId, UUID engagementId, UUID deliverableId,
                           UUID clientOrganizationId, UUID consultantOrganizationId) { }
}
