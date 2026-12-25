package tech.kayys.numou.construction.domain.contract;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.util.Currency;
import java.util.UUID;
import static org.assertj.core.api.Assertions.*;

class ConstructionContractTest {
    private ConstructionContract draftContract() {
        var client = new ContractParty(UUID.randomUUID(), "Project Owner Corp", ContractPartyRole.CLIENT);
        var contractor = new ContractParty(UUID.randomUUID(), "Main Contractor PT", ContractPartyRole.MAIN_CONTRACTOR);
        var value = new ContractValue(BigDecimal.valueOf(50_000_000_000L), Currency.getInstance("IDR"));
        return ConstructionContract.create(UUID.randomUUID(), "CTR-2026-001",
                "Bandung Office EPC", client, contractor, value);
    }

    @Test
    void reconstitutesPersistedContractWithoutRaisingCreationEvent() {
        var id = ConstructionContractId.generate();
        var projectId = UUID.randomUUID();
        var client = new ContractParty(UUID.randomUUID(), "Owner", ContractPartyRole.CLIENT);
        var contractor = new ContractParty(UUID.randomUUID(), "Builder", ContractPartyRole.MAIN_CONTRACTOR);
        var value = new ContractValue(new BigDecimal("125000.00"), Currency.getInstance("IDR"));

        var restored = ConstructionContract.reconstitute(id, projectId, "CTR-RESTORED",
                "Restored contract", client, contractor, value, ContractStatus.SUSPENDED);

        assertThat(restored.id()).isEqualTo(id);
        assertThat(restored.projectId()).isEqualTo(projectId);
        assertThat(restored.originalValue()).isEqualTo(value);
        assertThat(restored.status()).isEqualTo(ContractStatus.SUSPENDED);
        assertThat(restored.pullDomainEvents()).isEmpty();
        restored.activate();
        assertThat(restored.status()).isEqualTo(ContractStatus.ACTIVE);
        assertThat(restored.pullDomainEvents()).hasSize(1);
    }

    @Test
    void shouldCreateAndActivateContract() {
        var contract = draftContract();
        assertThat(contract.status()).isEqualTo(ContractStatus.DRAFT);
        contract.activate();
        assertThat(contract.status()).isEqualTo(ContractStatus.ACTIVE);
        assertThat(contract.pullDomainEvents()).hasSize(2);
    }

    @Test
    void shouldSuspendReactivateAndCloseWithEvents() {
        var contract = draftContract();
        contract.activate();
        contract.suspend("Safety investigation");
        assertThat(contract.status()).isEqualTo(ContractStatus.SUSPENDED);
        contract.activate();
        contract.close();
        assertThat(contract.status()).isEqualTo(ContractStatus.CLOSED);
        assertThat(contract.pullDomainEvents()).hasSize(5);
    }

    @Test
    void shouldTerminateActiveContractAndEmitEvent() {
        var contract = draftContract();
        contract.activate();
        contract.terminate("Material contractual breach");
        assertThat(contract.status()).isEqualTo(ContractStatus.TERMINATED);
        assertThat(contract.pullDomainEvents()).hasSize(3);
    }

    @Test
    void shouldRejectCloseFromDraftAndRepeatedClose() {
        var contract = draftContract();
        assertThatThrownBy(contract::close)
                .isInstanceOf(IllegalStateException.class);
        contract.activate();
        contract.close();
        assertThatThrownBy(contract::close)
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void shouldRejectBlankSuspensionAndTerminationReasons() {
        var contract = draftContract();
        contract.activate();
        assertThatThrownBy(() -> contract.suspend(" "))
                .isInstanceOf(IllegalArgumentException.class);
        contract.suspend("Valid reason");
        assertThatThrownBy(() -> contract.terminate(" "))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldRejectSameOrganizationAsBothContractParties() {
        var organizationId = UUID.randomUUID();
        var client = new ContractParty(organizationId, "Same Party", ContractPartyRole.CLIENT);
        var contractor = new ContractParty(organizationId, "Same Party", ContractPartyRole.MAIN_CONTRACTOR);
        var value = new ContractValue(BigDecimal.ONE, Currency.getInstance("IDR"));
        assertThatThrownBy(() -> ConstructionContract.create(UUID.randomUUID(),
                "CTR-2026-002", "Invalid Contract", client, contractor, value))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
