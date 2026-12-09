package tech.kayys.numou.construction.application.consultancy;

import io.smallrye.mutiny.Uni;
import tech.kayys.numou.construction.application.idempotency.IdempotentCommandExecutor;
import tech.kayys.numou.construction.domain.consultancy.ConsultancyEngagement;
import tech.kayys.numou.construction.spi.outbox.TransactionalOutboxEvent;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.util.HexFormat;
import java.util.Objects;
import java.util.UUID;

/**
 * Creates a consultancy engagement with tenant/actor authorization, a
 * transaction-bound idempotency outcome, and a durable creation event.
 * Persistence adapters must implement consultancy() and appendOutboxEvent()
 * on the same transaction connection.
 */
public final class CreateConsultancyEngagementHandler {
    private static final String OPERATION = "construction.consultancy.engagement.create.v1";
    private final IdempotentCommandExecutor idempotency;
    private final ConsultancyAuthorization authorization;
    private final Clock clock;

    public CreateConsultancyEngagementHandler(
            IdempotentCommandExecutor idempotency,
            ConsultancyAuthorization authorization,
            Clock clock) {
        this.idempotency = Objects.requireNonNull(idempotency, "idempotency");
        this.authorization = Objects.requireNonNull(authorization, "authorization");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public Uni<ConsultancyEngagementReceipt> handle(CreateConsultancyEngagementCommand command) {
        Objects.requireNonNull(command, "command");
        var context = command.context();
        String tenantId = context.tenantId();
        String fingerprint = fingerprint(command);
        return idempotency.execute(
                tenantId, command.idempotencyKey(), OPERATION, fingerprint,
                clock.instant(), ConsultancyEngagementReceipt.class,
                tx -> authorization.require(new ConsultancyAuthorization.AuthorizationRequest(
                                tenantId, context.actorId(), command.clientOrganizationId(),
                                ConsultancyAuthorization.Action.CREATE_ENGAGEMENT))
                        .flatMap(ignored -> {
                            ConsultancyEngagement engagement = ConsultancyEngagement.create(
                                    command.projectId(), command.clientOrganizationId(),
                                    command.consultantOrganizationId(), command.engagementNumber(),
                                    command.title(), command.scopeStatement());
                            return tx.consultancy().saveEngagement(tenantId, engagement)
                                    .flatMap(saved -> tx.appendOutboxEvent(event(command, saved))
                                            .map(nothing -> new ConsultancyEngagementReceipt(
                                                    saved.id().value(), saved.engagementNumber(),
                                                    saved.status(), saved.scopeRevision())));
                        }));
    }

    private TransactionalOutboxEvent event(
            CreateConsultancyEngagementCommand command, ConsultancyEngagement engagement) {
        String payload = "{\\"engagementId\\":\\"" + engagement.id().value()
                + "\\",\\"projectId\\":\\"" + engagement.projectId()
                + "\\",\\"action\\":\\"CREATED\\",\\"status\\":\\""
                + engagement.status().name() + "\\",\\"scopeRevision\\":"
                + engagement.scopeRevision() + ",\\"actorId\\":\\""
                + command.context().actorId() + "\\"}";
        return new TransactionalOutboxEvent(
                UUID.randomUUID(), command.context().tenantId(), "ConsultancyEngagement",
                engagement.id().value(), "ConsultancyEngagement.Created", payload, clock.instant());
    }

    private static String fingerprint(CreateConsultancyEngagementCommand command) {
        String canonical = String.join("\\n",
                command.projectId().toString(),
                command.clientOrganizationId().toString(),
                command.consultantOrganizationId().toString(),
                command.engagementNumber(),
                command.title(),
                command.scopeStatement());
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(canonical.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is required by the Java platform", impossible);
        }
    }
}
