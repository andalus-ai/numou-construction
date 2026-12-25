-- Immutable construction variation proposal history.
-- Every write is expected to share the caller's PostgreSQL transaction with its
-- command idempotency record and construction_outbox_event insert.
-- Tenant ownership is explicit; no FK is assumed for the existing ChangeOrder table.

CREATE TABLE construction_variation_proposal_head (
    tenant_id TEXT NOT NULL,
    change_order_id UUID NOT NULL,
    current_revision_id UUID NULL,
    current_revision_number INTEGER NOT NULL DEFAULT 0 CHECK (current_revision_number >= 0),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (tenant_id, change_order_id),
    CHECK ((current_revision_number = 0 AND current_revision_id IS NULL)
        OR (current_revision_number > 0 AND current_revision_id IS NOT NULL))
);

CREATE TABLE construction_variation_proposal_revision (
    tenant_id TEXT NOT NULL,
    change_order_id UUID NOT NULL,
    revision_id UUID NOT NULL,
    revision_number INTEGER NOT NULL CHECK (revision_number >= 1),
    supersedes_revision_id UUID NULL,
    created_at TIMESTAMPTZ NOT NULL,
    currency_code CHAR(3) NOT NULL,
    line_count INTEGER NOT NULL CHECK (line_count > 0),
    idempotency_key VARCHAR(255) NOT NULL,
    request_fingerprint CHAR(64) NOT NULL,
    PRIMARY KEY (tenant_id, change_order_id, revision_id),
    UNIQUE (tenant_id, change_order_id, revision_number),
    UNIQUE (tenant_id, idempotency_key),
    FOREIGN KEY (tenant_id, change_order_id)
        REFERENCES construction_variation_proposal_head (tenant_id, change_order_id)
        ON DELETE RESTRICT,
    FOREIGN KEY (tenant_id, change_order_id, supersedes_revision_id)
        REFERENCES construction_variation_proposal_revision (tenant_id, change_order_id, revision_id)
        ON DELETE RESTRICT,
    CHECK ((revision_number = 1 AND supersedes_revision_id IS NULL)
        OR (revision_number > 1 AND supersedes_revision_id IS NOT NULL))
);

ALTER TABLE construction_variation_proposal_head
    ADD CONSTRAINT fk_variation_head_current_revision
    FOREIGN KEY (tenant_id, change_order_id, current_revision_id)
    REFERENCES construction_variation_proposal_revision (tenant_id, change_order_id, revision_id)
    DEFERRABLE INITIALLY DEFERRED;

CREATE TABLE construction_variation_proposal_line (
    tenant_id TEXT NOT NULL,
    change_order_id UUID NOT NULL,
    revision_id UUID NOT NULL,
    line_id UUID NOT NULL,
    source_change_order_item_id UUID NOT NULL,
    proposed_amount NUMERIC(24, 8) NOT NULL CHECK (proposed_amount >= 0),
    currency_code CHAR(3) NOT NULL,
    description TEXT NOT NULL CHECK (length(btrim(description)) > 0),
    PRIMARY KEY (tenant_id, change_order_id, revision_id, line_id),
    FOREIGN KEY (tenant_id, change_order_id, revision_id)
        REFERENCES construction_variation_proposal_revision (tenant_id, change_order_id, revision_id)
        ON DELETE RESTRICT
);

CREATE INDEX idx_variation_proposal_history
    ON construction_variation_proposal_revision (tenant_id, change_order_id, revision_number DESC);

CREATE TABLE construction_variation_line_decision (
    tenant_id TEXT NOT NULL,
    change_order_id UUID NOT NULL,
    revision_id UUID NOT NULL,
    line_id UUID NOT NULL,
    reviewer_id UUID NOT NULL,
    outcome VARCHAR(24) NOT NULL
        CHECK (outcome IN ('APPROVED', 'PARTIALLY_APPROVED', 'REJECTED')),
    approved_amount NUMERIC(24, 8) NOT NULL CHECK (approved_amount >= 0),
    currency_code CHAR(3) NOT NULL,
    reason TEXT NULL,
    idempotency_key VARCHAR(255) NOT NULL,
    request_fingerprint CHAR(64) NOT NULL,
    decided_at TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (tenant_id, change_order_id, revision_id, line_id, reviewer_id),
    UNIQUE (tenant_id, idempotency_key),
    FOREIGN KEY (tenant_id, change_order_id, revision_id, line_id)
        REFERENCES construction_variation_proposal_line (tenant_id, change_order_id, revision_id, line_id)
        ON DELETE RESTRICT,
    CHECK ((outcome = 'APPROVED' AND reason IS NULL OR outcome = 'APPROVED')
        OR (outcome IN ('PARTIALLY_APPROVED', 'REJECTED') AND length(btrim(reason)) > 0)),
    CHECK ((outcome = 'REJECTED' AND approved_amount = 0)
        OR (outcome <> 'REJECTED'))
);

CREATE INDEX idx_variation_line_decision_revision
    ON construction_variation_line_decision (tenant_id, change_order_id, revision_id, line_id);

COMMENT ON TABLE construction_variation_proposal_head IS
    'Per-tenant serialization point for compare-and-set proposal revision appends.';
COMMENT ON TABLE construction_variation_proposal_revision IS
    'Append-only immutable proposal revision headers; never update or delete.';
COMMENT ON TABLE construction_variation_proposal_line IS
    'Append-only immutable line snapshots belonging to a proposal revision.';
COMMENT ON TABLE construction_variation_line_decision IS
    'Append-only reviewer decisions; a distinct reviewer may record a decision per line.';
