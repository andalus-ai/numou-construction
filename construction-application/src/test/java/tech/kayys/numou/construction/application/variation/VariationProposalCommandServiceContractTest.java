package tech.kayys.numou.construction.application.variation;

import org.junit.jupiter.api.Test;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class VariationProposalCommandServiceContractTest {
    @Test
    void commandContextRequiresTrustedTenantAndActor() {
        VariationProposalCommandContext context = new VariationProposalCommandContext() {
            public String tenantId() { return "tenant-a"; }
            public UUID actorId() { return UUID.randomUUID(); }
            public ChangeOrderAccess changeOrders(
                    tech.kayys.numou.construction.spi.idempotency.TransactionalCommandContext tx) {
                throw new UnsupportedOperationException();
            }
        };
        assertDoesNotThrow(context::validate);
    }

    @Test
    void commandContextRejectsMissingTenant() {
        VariationProposalCommandContext context = new VariationProposalCommandContext() {
            public String tenantId() { return " "; }
            public UUID actorId() { return UUID.randomUUID(); }
            public ChangeOrderAccess changeOrders(
                    tech.kayys.numou.construction.spi.idempotency.TransactionalCommandContext tx) {
                throw new UnsupportedOperationException();
            }
        };
        assertThrows(IllegalStateException.class, context::validate);
    }

    @Test
    void commandContextRejectsMissingActor() {
        VariationProposalCommandContext context = new VariationProposalCommandContext() {
            public String tenantId() { return "tenant-a"; }
            public UUID actorId() { return null; }
            public ChangeOrderAccess changeOrders(
                    tech.kayys.numou.construction.spi.idempotency.TransactionalCommandContext tx) {
                throw new UnsupportedOperationException();
            }
        };
        assertThrows(NullPointerException.class, context::validate);
    }
}
