-- Canonical, tenant-scoped persistence for construction contracts and variations.
-- This is separate from the effective-value/valuation ledger introduced by M05.5.
-- No Project-owned or Finance-owned tables are referenced here.

CREATE TABLE construction_contract (
    tenant_id TEXT NOT NULL,
    project_id UUID NOT NULL,
    contract_id UUID NOT NULL,
    contract_number VARCHAR(120) NOT NULL,
    title TEXT NOT NULL CHECK (length(btrim(title)) > 0),
    client_organization_ref_id UUID NOT NULL,
    client_name TEXT NOT NULL CHECK (length(btrim(client_name)) > 0),
    client_role VARCHAR(24) NOT NULL CHECK (client_role = 'CLIENT'),
    contractor_organization_ref_id UUID NOT NULL,
    contractor_name TEXT NOT NULL CHECK (length(btrim(contractor_name)) > 0),
    contractor_role VARCHAR(24) NOT NULL CHECK (contractor_role = 'MAIN_CONTRACTOR'),
    original_amount NUMERIC(24, 8) NOT NULL CHECK (original_amount >= 0),
    currency_code CHAR(3) NOT NULL CHECK (length(btrim(currency_code)) = 3),
    status VARCHAR(24) NOT NULL
        CHECK (status IN ('DRAFT', 'ACTIVE', 'SUSPENDED', 'TERMINATED', 'CLOSED')),
    aggregate_revision BIGINT NOT NULL DEFAULT 0 CHECK (aggregate_revision >= 0),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (tenant_id, contract_id),
    UNIQUE (tenant_id, project_id, contract_id),
    UNIQUE (tenant_id, project_id, contract_number),
    CHECK (client_organization_ref_id <> contractor_organization_ref_id)
);

CREATE INDEX idx_construction_contract_project
    ON construction_contract (tenant_id, project_id, contract_number);

CREATE TABLE construction_change_order (
    tenant_id TEXT NOT NULL,
    project_id UUID NOT NULL,
    contract_id UUID NOT NULL,
    change_order_id UUID NOT NULL,
    order_number VARCHAR(120) NOT NULL,
    title TEXT NOT NULL CHECK (length(btrim(title)) > 0),
    change_order_type VARCHAR(32) NOT NULL
        CHECK (change_order_type IN ('SCOPE_CHANGE', 'DESIGN_CHANGE', 'FIELD_CONDITION',
                                     'REGULATORY', 'CLIENT_REQUEST', 'OTHER')),
    status VARCHAR(24) NOT NULL
        CHECK (status IN ('DRAFT', 'SUBMITTED', 'UNDER_REVIEW', 'APPROVED',
                          'APPLIED', 'REJECTED', 'CANCELLED')),
    reason TEXT NULL,
    aggregate_revision BIGINT NOT NULL DEFAULT 0 CHECK (aggregate_revision >= 0),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (tenant_id, change_order_id),
    UNIQUE (tenant_id, project_id, contract_id, change_order_id),
    UNIQUE (tenant_id, contract_id, order_number),
    FOREIGN KEY (tenant_id, project_id, contract_id)
        REFERENCES construction_contract (tenant_id, project_id, contract_id)
        ON DELETE RESTRICT
);

CREATE INDEX idx_construction_change_order_contract
    ON construction_change_order (tenant_id, project_id, contract_id, order_number);

CREATE TABLE construction_change_order_item (
    tenant_id TEXT NOT NULL,
    project_id UUID NOT NULL,
    contract_id UUID NOT NULL,
    change_order_id UUID NOT NULL,
    item_id UUID NOT NULL,
    boq_item_id UUID NULL,
    variation_type VARCHAR(24) NOT NULL
        CHECK (variation_type IN ('ADD_QUANTITY', 'REDUCE_QUANTITY', 'NEW_ITEM',
                                  'DELETE_ITEM', 'RATE_ADJUSTMENT')),
    quantity_delta NUMERIC(24, 8) NOT NULL CHECK (quantity_delta <> 0),
    unit_rate NUMERIC(24, 8) NOT NULL CHECK (unit_rate >= 0),
    quantity_unit TEXT NULL,
    currency_code CHAR(3) NULL,
    justification TEXT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (tenant_id, item_id),
    UNIQUE (tenant_id, change_order_id, item_id),
    FOREIGN KEY (tenant_id, project_id, contract_id, change_order_id)
        REFERENCES construction_change_order
            (tenant_id, project_id, contract_id, change_order_id)
        ON DELETE RESTRICT,
    CHECK (variation_type = 'NEW_ITEM' OR boq_item_id IS NOT NULL),
    CHECK ((quantity_unit IS NULL AND currency_code IS NULL)
        OR (quantity_unit IS NOT NULL AND length(btrim(quantity_unit)) > 0
            AND currency_code IS NOT NULL AND length(btrim(currency_code)) = 3))
);

CREATE INDEX idx_construction_change_order_item_order
    ON construction_change_order_item (tenant_id, project_id, contract_id, change_order_id);

COMMENT ON TABLE construction_contract IS
    'Canonical construction contract aggregate state; aggregate_revision is the optimistic-lock token.';
COMMENT ON TABLE construction_change_order IS
    'Canonical construction change-order aggregate state; contract relationship is tenant/project scoped.';
COMMENT ON TABLE construction_change_order_item IS
    'Canonical variation item state; currency and quantity unit may both be null only for legacy unpriced items.';
