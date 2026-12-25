package tech.kayys.numou.construction.application.variation.handler;

import io.smallrye.mutiny.Uni;
import tech.kayys.numou.construction.application.variation.command.ApplyChangeOrderCommand;
import tech.kayys.numou.construction.domain.variation.ContractVariationValuationSnapshot;
import tech.kayys.numou.construction.spi.variation.VariationApplicationActorContext;
import tech.kayys.numou.construction.spi.variation.VariationApplicationTenantContext;
import tech.kayys.numou.construction.spi.variation.ChangeOrderApplicationWorkflow;
import tech.kayys.numou.foundation.application.command.CommandHandler;
import java.time.Clock;
import java.util.Objects;

/** Application entry point; authentication context is never accepted from the command body. */
public final class ApplyChangeOrderHandler
        implements CommandHandler<ApplyChangeOrderCommand, ContractVariationValuationSnapshot> {
    private final ChangeOrderApplicationWorkflow workflow;
    private final Clock clock;
    private final VariationApplicationActorContext actorContext;
    private final VariationApplicationTenantContext tenantContext;

    public ApplyChangeOrderHandler(ChangeOrderApplicationWorkflow workflow, Clock clock,
            VariationApplicationActorContext actorContext, VariationApplicationTenantContext tenantContext) {
        this.workflow = Objects.requireNonNull(workflow, "Workflow cannot be null");
        this.clock = Objects.requireNonNull(clock, "Clock cannot be null");
        this.actorContext = Objects.requireNonNull(actorContext, "Actor context cannot be null");
        this.tenantContext = Objects.requireNonNull(tenantContext, "Tenant context cannot be null");
    }

    @Override
    public Uni<ContractVariationValuationSnapshot> handle(ApplyChangeOrderCommand command) {
        Objects.requireNonNull(command, "Command cannot be null");
        String tenantId = tenantContext.requireTenantId();
        if (tenantId == null || tenantId.isBlank()) {
            throw new IllegalStateException("Authenticated tenant context is required");
        }
        return Uni.createFrom().completionStage(workflow.apply(
                tenantId, command.projectId(), command.changeOrderId(),
                actorContext.requireActorId(), clock.instant()));
    }
}