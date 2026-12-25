-- Additive, tenant-scoped ledger for effective construction contract values and
-- immutable applied-variation valuation snapshots.
-- All writes must execute on the caller's transaction-bound SqlConnection.
-- The existing contract and change-order tables are not assumed to be PostgreSQL-backed.

CREATE TABLE construction_contract_variation_balance (
    tenant_id TEXT NOT NULL,
    project_id UUID NOT NULL,
    contract_id UUID NOT NULL,
    original_amount NUMERIC(24, 8) NOT NULL CHECK (original_amount >= 0),
    effective_amount NUMERIC(24, 8) NOT NULL CHECK (effective_amount >= 0),
    currency_code CHAR(3) NOT NULL,
    revision BIGINT NOT NULL DEFAULT 0 CHECK (revision >= 0),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (tenant_id, contract_id),
    UNIQUE (tenant_id, project_id, contract_id),
    CHECK (length(btrim(currency_code)) = 3)
);

CREATE TABLE construction_contract_variation_valuation (
    tenant_id TEXT NOT NULL,
    project_id UUID NOT NULL,
    contract_id UUID NOT NULL,
    change_order_id UUID NOT NULL,
    valuation_revision INTEGER NOT NULL CHECK (valuation_revision > 0),
    contract_revision BIGINT NOT NULL CHECK (contract_revision > 0),
    actor_id UUID NOT NULL,
    original_amount NUMERIC(24, 8) NOT NULL CHECK (original_amount >= 0),
    signed_adjustment NUMERIC(24, 8) NOT NULL CHECK (signed_adjustment <> 0),
    revised_amount NUMERIC(24, 8) NOT NULL CHECK (revised_amount >= 0),
    currency_code CHAR(3) NOT NULL,
    applied_at TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (tenant_id, change_order_id),
    UNIQUE (tenant_id, contract_id, contract_revision),
    UNIQUE (tenant_id, change_order_id, valuation_revision),
    FOREIGN KEY (tenant_id, project_id, contract_id)
        REFERENCES construction_contract_variation_balance (tenant_id, project_id, contract_id)
        ON DELETE RESTRICT,
    CHECK (revised_amount = original_amount + signed_adjustment)
);

CREATE TABLE construction_contract_variation_valuation_item (
    tenant_id TEXT NOT NULL,
    change_order_id UUID NOT NULL,
    item_id UUID NOT NULL,
    ordinal INTEGER NOT NULL CHECK (ordinal >= 0),
    PRIMARY KEY (tenant_id, change_order_id, item_id),
    UNIQUE (tenant_id, change_order_id, ordinal),
    FOREIGN KEY (tenant_id, change_order_id)
        REFERENCES construction_contract_variation_valuation (tenant_id, change_order_id)
        ON DELETE RESTRICT
);

CREATE INDEX idx_construction_variation_valuation_contract
    ON construction_contract_variation_valuation (tenant_id, contract_id, contract_revision);

COMMENT ON TABLE construction_contract_variation_balance IS
    'Tenant-scoped effective construction contract value; original amount is immutable and revision is compare-and-set.';
COMMENT ON TABLE construction_contract_variation_valuation IS
    'Append-only applied variation valuation audit; one application per tenant/change order.';
COMMENT ON TABLE construction_contract_variation_valuation_item IS
    'Immutable ordered item identifiers included in an applied variation valuation.';
