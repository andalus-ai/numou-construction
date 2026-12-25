package tech.kayys.numou.construction.spi.budget;

import java.util.concurrent.CompletionStage;

/**
 * Outbound port to the authoritative Numou Budget capability.
 * Implementations must derive tenant and actor identity from trusted runtime context,
 * not from caller-supplied request fields.
 */
public interface BudgetControlPort {
    CompletionStage<BudgetControlDecision> evaluate(BudgetControlRequest request);
}
