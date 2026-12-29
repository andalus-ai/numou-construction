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
        };
        assertDoesNotThrow(context::validate);
    }

    @Test
    void commandContextRejectsMissingTenant() {
        VariationProposalCommandContext context = new VariationProposalCommandContext() {
            public String tenantId() { return " "; }
            public UUID actorId() { return UUID.randomUUID(); }
        };
        assertThrows(IllegalStateException.class, context::validate);
    }

    @Test
    void commandContextRejectsMissingActor() {
        VariationProposalCommandContext context = new VariationProposalCommandContext() {
            public String tenantId() { return "tenant-a"; }
            public UUID actorId() { return null; }
        };
        assertThrows(NullPointerException.class, context::validate);
    }
}
