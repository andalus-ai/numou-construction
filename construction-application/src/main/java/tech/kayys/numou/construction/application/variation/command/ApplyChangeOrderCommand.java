package tech.kayys.numou.construction.application.variation.command;

import tech.kayys.numou.foundation.application.command.Command;
import java.util.Objects;
import java.util.UUID;

/** Requests application of an already approved construction variation. */
public record ApplyChangeOrderCommand(UUID projectId, UUID changeOrderId) implements Command {
    public ApplyChangeOrderCommand {
        Objects.requireNonNull(projectId, "Project id is required");
        Objects.requireNonNull(changeOrderId, "Change order id is required");
    }
}