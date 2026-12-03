--liquibase formatted sql

--changeset invoiceiq:013-purchase-order-tables
CREATE TABLE purchase_order (
    id              UUID PRIMARY KEY,
    organization_id UUID           NOT NULL REFERENCES organization (id),
    vendor_id       UUID           NOT NULL,
    po_number       VARCHAR(128)   NOT NULL,
    currency_code   CHAR(3)        NOT NULL DEFAULT 'INR',
    order_date      DATE           NOT NULL,
    valid_until     DATE,
    status          VARCHAR(32)    NOT NULL DEFAULT 'OPEN',
    total_amount    NUMERIC(19, 4) NOT NULL,
    created_at      TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_po_org_id UNIQUE (organization_id, id),
    CONSTRAINT uq_po_org_number UNIQUE (organization_id, po_number),
    CONSTRAINT fk_po_vendor_same_org
        FOREIGN KEY (organization_id, vendor_id) REFERENCES vendor (organization_id, id),
    CONSTRAINT chk_po_status CHECK (status IN ('OPEN', 'PARTIALLY_MATCHED', 'CLOSED', 'CANCELLED'))
);

CREATE TABLE purchase_order_line (
    id                 UUID PRIMARY KEY,
    organization_id    UUID           NOT NULL,
    purchase_order_id  UUID           NOT NULL,
    line_number        INTEGER        NOT NULL,
    description        VARCHAR(512)   NOT NULL,
    item_code          VARCHAR(128),
    ordered_quantity   NUMERIC(19, 6) NOT NULL,
    unit_price         NUMERIC(19, 4) NOT NULL,
    line_total         NUMERIC(19, 4) NOT NULL,
    quantity_tolerance NUMERIC(9, 6)  NOT NULL DEFAULT 0,
    price_tolerance    NUMERIC(9, 6)  NOT NULL DEFAULT 0,
    CONSTRAINT uq_po_line_org_id UNIQUE (organization_id, id),
    CONSTRAINT uq_po_line_org_po_num UNIQUE (organization_id, purchase_order_id, line_number),
    CONSTRAINT fk_po_line_po_same_org
        FOREIGN KEY (organization_id, purchase_order_id) REFERENCES purchase_order (organization_id, id)
);

--changeset invoiceiq:014-invoice-po-matching-tables
CREATE TABLE invoice_po_match (
    id                UUID PRIMARY KEY,
    organization_id   UUID           NOT NULL,
    invoice_id        UUID           NOT NULL,
    purchase_order_id UUID           NOT NULL,
    match_status      VARCHAR(32)    NOT NULL,
    matched_amount    NUMERIC(19, 4) NOT NULL,
    unmatched_amount  NUMERIC(19, 4) NOT NULL,
    evaluated_at      TIMESTAMPTZ    NOT NULL,
    rule_version      VARCHAR(64)    NOT NULL,
    reviewed_by       UUID           REFERENCES user_account (id),
    CONSTRAINT uq_invoice_po_match_org_id UNIQUE (organization_id, id),
    CONSTRAINT fk_match_invoice_same_org
        FOREIGN KEY (organization_id, invoice_id) REFERENCES invoice (organization_id, id),
    CONSTRAINT fk_match_po_same_org
        FOREIGN KEY (organization_id, purchase_order_id) REFERENCES purchase_order (organization_id, id),
    CONSTRAINT chk_invoice_po_match_status CHECK (
        match_status IN ('MATCHED', 'PARTIALLY_MATCHED', 'UNMATCHED', 'OUT_OF_TOLERANCE')
    )
);

CREATE TABLE invoice_po_match_line (
    id                     UUID PRIMARY KEY,
    organization_id        UUID           NOT NULL,
    invoice_po_match_id    UUID           NOT NULL,
    invoice_line_item_id   UUID,
    purchase_order_line_id UUID,
    matched_quantity       NUMERIC(19, 6) NOT NULL,
    matched_amount         NUMERIC(19, 4) NOT NULL,
    variance_amount        NUMERIC(19, 4) NOT NULL,
    match_status           VARCHAR(32)    NOT NULL,
    explanation_code       VARCHAR(64)    NOT NULL,
    CONSTRAINT fk_match_line_match_same_org
        FOREIGN KEY (organization_id, invoice_po_match_id) REFERENCES invoice_po_match (organization_id, id),
    CONSTRAINT fk_match_line_inv_line_same_org
        FOREIGN KEY (organization_id, invoice_line_item_id) REFERENCES invoice_line_item (organization_id, id),
    CONSTRAINT fk_match_line_po_line_same_org
        FOREIGN KEY (organization_id, purchase_order_line_id) REFERENCES purchase_order_line (organization_id, id)
);

--changeset invoiceiq:015-approval-workflow-tables
CREATE TABLE approval_policy (
    id                 UUID PRIMARY KEY,
    organization_id    UUID         NOT NULL REFERENCES organization (id),
    name               VARCHAR(255) NOT NULL,
    policy_version     INTEGER      NOT NULL DEFAULT 1,
    is_active          BOOLEAN      NOT NULL DEFAULT TRUE,
    configuration_json JSONB        NOT NULL,
    created_at         TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at         TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_approval_policy_org_id UNIQUE (organization_id, id)
);

CREATE TABLE approval_request (
    id              UUID PRIMARY KEY,
    organization_id UUID        NOT NULL,
    invoice_id      UUID        NOT NULL,
    policy_id       UUID        NOT NULL,
    status          VARCHAR(32) NOT NULL,
    current_step    INTEGER     NOT NULL DEFAULT 1,
    submitted_by    UUID        NOT NULL REFERENCES user_account (id),
    submitted_at    TIMESTAMPTZ NOT NULL,
    completed_at    TIMESTAMPTZ,
    version         INTEGER     NOT NULL DEFAULT 0,
    CONSTRAINT uq_approval_request_org_id UNIQUE (organization_id, id),
    CONSTRAINT fk_approval_req_invoice_same_org
        FOREIGN KEY (organization_id, invoice_id) REFERENCES invoice (organization_id, id),
    CONSTRAINT fk_approval_req_policy_same_org
        FOREIGN KEY (organization_id, policy_id) REFERENCES approval_policy (organization_id, id),
    CONSTRAINT chk_approval_request_status CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'CANCELLED'))
);

CREATE TABLE approval_task (
    id                  UUID PRIMARY KEY,
    organization_id     UUID        NOT NULL,
    approval_request_id UUID        NOT NULL,
    assignee_user_id    UUID        REFERENCES user_account (id),
    assignee_role_code  VARCHAR(64),
    step_number         INTEGER     NOT NULL DEFAULT 1,
    status              VARCHAR(32) NOT NULL,
    due_at              TIMESTAMPTZ,
    version             INTEGER     NOT NULL DEFAULT 0,
    CONSTRAINT uq_approval_task_org_id UNIQUE (organization_id, id),
    CONSTRAINT fk_approval_task_req_same_org
        FOREIGN KEY (organization_id, approval_request_id) REFERENCES approval_request (organization_id, id),
    CONSTRAINT chk_approval_task_status CHECK (status IN ('PENDING', 'COMPLETED', 'CANCELLED'))
);

CREATE INDEX idx_approval_task_org_status ON approval_task (organization_id, status, assignee_user_id);

CREATE TABLE approval_decision (
    id               UUID PRIMARY KEY,
    organization_id  UUID        NOT NULL,
    approval_task_id UUID        NOT NULL,
    actor_user_id    UUID        NOT NULL REFERENCES user_account (id),
    decision         VARCHAR(32) NOT NULL,
    reason           VARCHAR(1024),
    decided_at       TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_approval_decision_org_task UNIQUE (organization_id, approval_task_id),
    CONSTRAINT fk_approval_decision_task_same_org
        FOREIGN KEY (organization_id, approval_task_id) REFERENCES approval_task (organization_id, id),
    CONSTRAINT chk_approval_decision_type CHECK (decision IN ('APPROVED', 'REJECTED'))
);

--changeset invoiceiq:016-tenant-rls-slice-4
ALTER TABLE purchase_order ENABLE ROW LEVEL SECURITY;
ALTER TABLE purchase_order FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_purchase_order ON purchase_order
    USING (organization_id = NULLIF(current_setting('app.current_organization_id', true), '')::UUID)
    WITH CHECK (organization_id = NULLIF(current_setting('app.current_organization_id', true), '')::UUID);

ALTER TABLE purchase_order_line ENABLE ROW LEVEL SECURITY;
ALTER TABLE purchase_order_line FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_purchase_order_line ON purchase_order_line
    USING (organization_id = NULLIF(current_setting('app.current_organization_id', true), '')::UUID)
    WITH CHECK (organization_id = NULLIF(current_setting('app.current_organization_id', true), '')::UUID);

ALTER TABLE invoice_po_match ENABLE ROW LEVEL SECURITY;
ALTER TABLE invoice_po_match FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_invoice_po_match ON invoice_po_match
    USING (organization_id = NULLIF(current_setting('app.current_organization_id', true), '')::UUID)
    WITH CHECK (organization_id = NULLIF(current_setting('app.current_organization_id', true), '')::UUID);

ALTER TABLE invoice_po_match_line ENABLE ROW LEVEL SECURITY;
ALTER TABLE invoice_po_match_line FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_invoice_po_match_line ON invoice_po_match_line
    USING (organization_id = NULLIF(current_setting('app.current_organization_id', true), '')::UUID)
    WITH CHECK (organization_id = NULLIF(current_setting('app.current_organization_id', true), '')::UUID);

ALTER TABLE approval_policy ENABLE ROW LEVEL SECURITY;
ALTER TABLE approval_policy FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_approval_policy ON approval_policy
    USING (organization_id = NULLIF(current_setting('app.current_organization_id', true), '')::UUID)
    WITH CHECK (organization_id = NULLIF(current_setting('app.current_organization_id', true), '')::UUID);

ALTER TABLE approval_request ENABLE ROW LEVEL SECURITY;
ALTER TABLE approval_request FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_approval_request ON approval_request
    USING (organization_id = NULLIF(current_setting('app.current_organization_id', true), '')::UUID)
    WITH CHECK (organization_id = NULLIF(current_setting('app.current_organization_id', true), '')::UUID);

ALTER TABLE approval_task ENABLE ROW LEVEL SECURITY;
ALTER TABLE approval_task FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_approval_task ON approval_task
    USING (organization_id = NULLIF(current_setting('app.current_organization_id', true), '')::UUID)
    WITH CHECK (organization_id = NULLIF(current_setting('app.current_organization_id', true), '')::UUID);

ALTER TABLE approval_decision ENABLE ROW LEVEL SECURITY;
ALTER TABLE approval_decision FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_approval_decision ON approval_decision
    USING (organization_id = NULLIF(current_setting('app.current_organization_id', true), '')::UUID)
    WITH CHECK (organization_id = NULLIF(current_setting('app.current_organization_id', true), '')::UUID);
