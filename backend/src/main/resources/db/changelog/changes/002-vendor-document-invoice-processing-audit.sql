--liquibase formatted sql

--changeset invoiceiq:004-vendor-tables
CREATE TABLE vendor (
    id                    UUID PRIMARY KEY,
    organization_id       UUID         NOT NULL REFERENCES organization (id),
    vendor_code           VARCHAR(64),
    legal_name            VARCHAR(255) NOT NULL,
    display_name          VARCHAR(255) NOT NULL,
    country_code          CHAR(2)      NOT NULL DEFAULT 'IN',
    default_currency_code CHAR(3)      NOT NULL DEFAULT 'INR',
    status                VARCHAR(32)  NOT NULL DEFAULT 'ACTIVE',
    created_at            TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at            TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_vendor_org_id UNIQUE (organization_id, id),
    CONSTRAINT chk_vendor_status CHECK (status IN ('ACTIVE', 'INACTIVE', 'BLOCKED'))
);

CREATE UNIQUE INDEX uq_vendor_org_code ON vendor (organization_id, vendor_code) WHERE vendor_code IS NOT NULL;
CREATE INDEX idx_vendor_org_legal_name ON vendor (organization_id, legal_name);

CREATE TABLE vendor_tax_identifier (
    id               UUID PRIMARY KEY,
    organization_id  UUID         NOT NULL,
    vendor_id        UUID         NOT NULL,
    scheme_code      VARCHAR(32)  NOT NULL,
    identifier_value VARCHAR(128) NOT NULL,
    country_code     CHAR(2)      NOT NULL,
    valid_from       DATE,
    valid_to         DATE,
    is_primary       BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT fk_vendor_tax_vendor_same_org
        FOREIGN KEY (organization_id, vendor_id) REFERENCES vendor (organization_id, id)
);

CREATE INDEX idx_vendor_tax_org_scheme_val ON vendor_tax_identifier (organization_id, scheme_code, identifier_value);

--changeset invoiceiq:005-document-and-invoice-tables
CREATE TABLE document (
    id                UUID PRIMARY KEY,
    organization_id   UUID          NOT NULL REFERENCES organization (id),
    storage_provider  VARCHAR(32)   NOT NULL,
    bucket_name       VARCHAR(255)  NOT NULL,
    object_key        VARCHAR(1024) NOT NULL,
    original_filename VARCHAR(255)  NOT NULL,
    content_type      VARCHAR(128)  NOT NULL,
    size_bytes        BIGINT        NOT NULL,
    sha256_checksum   VARCHAR(64)   NOT NULL,
    page_count        INTEGER,
    scan_status       VARCHAR(32)   NOT NULL DEFAULT 'PENDING',
    uploaded_by       UUID          NOT NULL REFERENCES user_account (id),
    created_at        TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_document_org_id UNIQUE (organization_id, id),
    CONSTRAINT uq_document_org_object_key UNIQUE (organization_id, object_key),
    CONSTRAINT chk_document_scan_status CHECK (scan_status IN ('PENDING', 'CLEAN', 'QUARANTINED', 'SKIPPED'))
);

CREATE TABLE invoice (
    id                        UUID PRIMARY KEY,
    organization_id           UUID           NOT NULL REFERENCES organization (id),
    vendor_id                 UUID,
    document_id               UUID           NOT NULL,
    invoice_number            VARCHAR(128),
    normalized_invoice_number VARCHAR(128),
    invoice_date              DATE,
    due_date                  DATE,
    currency_code             CHAR(3)        NOT NULL DEFAULT 'INR',
    subtotal_amount           NUMERIC(19, 4),
    discount_amount           NUMERIC(19, 4),
    tax_amount                NUMERIC(19, 4),
    total_amount              NUMERIC(19, 4),
    amount_due                NUMERIC(19, 4),
    status                    VARCHAR(32)    NOT NULL,
    source_type               VARCHAR(32)    NOT NULL DEFAULT 'WEB_UPLOAD',
    uploaded_by               UUID           NOT NULL REFERENCES user_account (id),
    version                   INTEGER        NOT NULL DEFAULT 0,
    created_at                TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at                TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_invoice_org_id UNIQUE (organization_id, id),
    CONSTRAINT fk_invoice_vendor_same_org
        FOREIGN KEY (organization_id, vendor_id) REFERENCES vendor (organization_id, id),
    CONSTRAINT fk_invoice_document_same_org
        FOREIGN KEY (organization_id, document_id) REFERENCES document (organization_id, id),
    CONSTRAINT chk_invoice_status CHECK (
        status IN (
            'UPLOADED', 'QUEUED', 'PROCESSING', 'EXTRACTED', 'VALIDATING',
            'NEEDS_REVIEW', 'READY_FOR_APPROVAL', 'PENDING_APPROVAL',
            'APPROVED', 'REJECTED', 'FAILED', 'CANCELLED'
        )
    ),
    CONSTRAINT chk_invoice_source_type CHECK (source_type IN ('WEB_UPLOAD', 'API_UPLOAD', 'MANUAL'))
);

CREATE INDEX idx_invoice_org_status_created ON invoice (organization_id, status, created_at DESC);
CREATE INDEX idx_invoice_org_vendor_date ON invoice (organization_id, vendor_id, invoice_date DESC);
CREATE INDEX idx_invoice_org_norm_number ON invoice (organization_id, normalized_invoice_number);
CREATE INDEX idx_invoice_org_due_status ON invoice (organization_id, due_date, status);

--changeset invoiceiq:006-processing-job-and-audit-tables
CREATE TABLE processing_job (
    id                 UUID PRIMARY KEY,
    organization_id    UUID         NOT NULL REFERENCES organization (id),
    invoice_id         UUID         NOT NULL,
    job_type           VARCHAR(64)  NOT NULL,
    status             VARCHAR(32)  NOT NULL,
    idempotency_key    VARCHAR(128) NOT NULL,
    attempt_count      INTEGER      NOT NULL DEFAULT 0,
    max_attempts       INTEGER      NOT NULL DEFAULT 5,
    available_at       TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    locked_at          TIMESTAMPTZ,
    locked_by          VARCHAR(128),
    lease_expires_at   TIMESTAMPTZ,
    last_error_code    VARCHAR(64),
    last_error_summary VARCHAR(512),
    created_at         TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at         TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_processing_job_org_idempotency UNIQUE (organization_id, idempotency_key),
    CONSTRAINT fk_processing_job_invoice_same_org
        FOREIGN KEY (organization_id, invoice_id) REFERENCES invoice (organization_id, id),
    CONSTRAINT chk_processing_job_status CHECK (
        status IN ('QUEUED', 'CLAIMED', 'RETRY_WAIT', 'COMPLETED', 'FAILED', 'DEAD_LETTER')
    )
);

CREATE INDEX idx_processing_job_claimable
    ON processing_job (status, available_at)
    WHERE status IN ('QUEUED', 'RETRY_WAIT');

CREATE INDEX idx_processing_job_org_invoice ON processing_job (organization_id, invoice_id);

CREATE TABLE audit_event (
    id                 UUID PRIMARY KEY,
    organization_id    UUID        NOT NULL REFERENCES organization (id),
    actor_type         VARCHAR(32) NOT NULL,
    actor_id           UUID,
    action_code        VARCHAR(64) NOT NULL,
    resource_type      VARCHAR(64) NOT NULL,
    resource_id        UUID        NOT NULL,
    correlation_id     VARCHAR(128),
    before_summary_json JSONB,
    after_summary_json JSONB,
    created_at         TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_audit_actor_type CHECK (actor_type IN ('USER', 'SYSTEM', 'WORKER'))
);

CREATE INDEX idx_audit_event_org_created ON audit_event (organization_id, created_at DESC);

--changeset invoiceiq:007-tenant-rls-slice-2
ALTER TABLE vendor ENABLE ROW LEVEL SECURITY;
ALTER TABLE vendor FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_vendor ON vendor
    USING (organization_id = NULLIF(current_setting('app.current_organization_id', true), '')::UUID)
    WITH CHECK (organization_id = NULLIF(current_setting('app.current_organization_id', true), '')::UUID);

ALTER TABLE vendor_tax_identifier ENABLE ROW LEVEL SECURITY;
ALTER TABLE vendor_tax_identifier FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_vendor_tax_identifier ON vendor_tax_identifier
    USING (organization_id = NULLIF(current_setting('app.current_organization_id', true), '')::UUID)
    WITH CHECK (organization_id = NULLIF(current_setting('app.current_organization_id', true), '')::UUID);

ALTER TABLE document ENABLE ROW LEVEL SECURITY;
ALTER TABLE document FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_document ON document
    USING (organization_id = NULLIF(current_setting('app.current_organization_id', true), '')::UUID)
    WITH CHECK (organization_id = NULLIF(current_setting('app.current_organization_id', true), '')::UUID);

ALTER TABLE invoice ENABLE ROW LEVEL SECURITY;
ALTER TABLE invoice FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_invoice ON invoice
    USING (organization_id = NULLIF(current_setting('app.current_organization_id', true), '')::UUID)
    WITH CHECK (organization_id = NULLIF(current_setting('app.current_organization_id', true), '')::UUID);

ALTER TABLE processing_job ENABLE ROW LEVEL SECURITY;
ALTER TABLE processing_job FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_processing_job ON processing_job
    USING (organization_id = NULLIF(current_setting('app.current_organization_id', true), '')::UUID)
    WITH CHECK (organization_id = NULLIF(current_setting('app.current_organization_id', true), '')::UUID);

ALTER TABLE audit_event ENABLE ROW LEVEL SECURITY;
ALTER TABLE audit_event FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_audit_event ON audit_event
    USING (organization_id = NULLIF(current_setting('app.current_organization_id', true), '')::UUID)
    WITH CHECK (organization_id = NULLIF(current_setting('app.current_organization_id', true), '')::UUID);
