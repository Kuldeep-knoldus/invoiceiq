--liquibase formatted sql

--changeset invoiceiq:017-invoice-field-correction-and-notification
CREATE TABLE invoice_field_correction (
    id                  UUID PRIMARY KEY,
    organization_id     UUID         NOT NULL,
    invoice_id          UUID         NOT NULL,
    field_path          VARCHAR(255) NOT NULL,
    previous_value_json JSONB,
    corrected_value_json JSONB       NOT NULL,
    corrected_by        UUID         NOT NULL REFERENCES user_account (id),
    correction_reason   VARCHAR(512),
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT fk_field_correction_invoice_same_org
        FOREIGN KEY (organization_id, invoice_id) REFERENCES invoice (organization_id, id)
);

CREATE TABLE notification (
    id                UUID PRIMARY KEY,
    organization_id   UUID         NOT NULL REFERENCES organization (id),
    recipient_user_id UUID         NOT NULL REFERENCES user_account (id),
    notification_type VARCHAR(64)  NOT NULL,
    title             VARCHAR(255) NOT NULL,
    body              VARCHAR(1024) NOT NULL,
    read_at           TIMESTAMPTZ,
    created_at        TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_notification_org_recipient ON notification (organization_id, recipient_user_id, created_at DESC);

--changeset invoiceiq:018-tenant-rls-slice-5
ALTER TABLE invoice_field_correction ENABLE ROW LEVEL SECURITY;
ALTER TABLE invoice_field_correction FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_invoice_field_correction ON invoice_field_correction
    USING (organization_id = NULLIF(current_setting('app.current_organization_id', true), '')::UUID)
    WITH CHECK (organization_id = NULLIF(current_setting('app.current_organization_id', true), '')::UUID);

ALTER TABLE notification ENABLE ROW LEVEL SECURITY;
ALTER TABLE notification FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_notification ON notification
    USING (organization_id = NULLIF(current_setting('app.current_organization_id', true), '')::UUID)
    WITH CHECK (organization_id = NULLIF(current_setting('app.current_organization_id', true), '')::UUID);
