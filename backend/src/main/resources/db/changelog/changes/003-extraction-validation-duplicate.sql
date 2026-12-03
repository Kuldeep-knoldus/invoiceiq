--liquibase formatted sql

--changeset invoiceiq:008-invoice-line-items-and-tax
CREATE TABLE invoice_line_item (
    id                     UUID PRIMARY KEY,
    organization_id        UUID           NOT NULL,
    invoice_id             UUID           NOT NULL,
    line_number            INTEGER        NOT NULL,
    description            VARCHAR(512)   NOT NULL,
    vendor_item_code       VARCHAR(128),
    quantity               NUMERIC(19, 6) NOT NULL,
    unit_of_measure        VARCHAR(32),
    unit_price             NUMERIC(19, 4) NOT NULL,
    discount_amount        NUMERIC(19, 4) NOT NULL DEFAULT 0,
    tax_amount             NUMERIC(19, 4) NOT NULL DEFAULT 0,
    line_total             NUMERIC(19, 4) NOT NULL,
    purchase_order_line_id UUID,
    CONSTRAINT uq_invoice_line_org_id UNIQUE (organization_id, id),
    CONSTRAINT uq_invoice_line_org_inv_num UNIQUE (organization_id, invoice_id, line_number),
    CONSTRAINT fk_invoice_line_invoice_same_org
        FOREIGN KEY (organization_id, invoice_id) REFERENCES invoice (organization_id, id)
);

CREATE TABLE invoice_tax (
    id                   UUID PRIMARY KEY,
    organization_id      UUID           NOT NULL,
    invoice_id           UUID           NOT NULL,
    invoice_line_item_id UUID,
    tax_scheme_code      VARCHAR(32)    NOT NULL,
    tax_type_code        VARCHAR(32)    NOT NULL,
    tax_rate             NUMERIC(9, 6)  NOT NULL,
    taxable_amount       NUMERIC(19, 4) NOT NULL,
    tax_amount           NUMERIC(19, 4) NOT NULL,
    jurisdiction_code    VARCHAR(64),
    CONSTRAINT fk_invoice_tax_invoice_same_org
        FOREIGN KEY (organization_id, invoice_id) REFERENCES invoice (organization_id, id),
    CONSTRAINT fk_invoice_tax_line_same_org
        FOREIGN KEY (organization_id, invoice_line_item_id) REFERENCES invoice_line_item (organization_id, id)
);

--changeset invoiceiq:009-extraction-and-ai-execution
CREATE TABLE ai_execution (
    id                UUID PRIMARY KEY,
    organization_id   UUID         NOT NULL REFERENCES organization (id),
    invoice_id        UUID,
    processing_job_id UUID,
    agent_code        VARCHAR(64)  NOT NULL,
    provider          VARCHAR(64)  NOT NULL,
    model_name        VARCHAR(128) NOT NULL,
    prompt_version    VARCHAR(64)  NOT NULL,
    schema_version    VARCHAR(64)  NOT NULL,
    status            VARCHAR(32)  NOT NULL,
    started_at        TIMESTAMPTZ  NOT NULL,
    completed_at      TIMESTAMPTZ,
    input_tokens      INTEGER,
    output_tokens     INTEGER,
    error_category    VARCHAR(64),
    CONSTRAINT chk_ai_execution_status CHECK (status IN ('STARTED', 'SUCCEEDED', 'FAILED'))
);

CREATE INDEX idx_ai_execution_org_invoice_started ON ai_execution (organization_id, invoice_id, started_at DESC);

CREATE TABLE invoice_extraction (
    id                UUID PRIMARY KEY,
    organization_id   UUID        NOT NULL,
    invoice_id        UUID        NOT NULL,
    document_id       UUID        NOT NULL,
    extractor_version VARCHAR(64) NOT NULL,
    model_provider    VARCHAR(64) NOT NULL,
    model_name        VARCHAR(128) NOT NULL,
    schema_version    VARCHAR(64) NOT NULL,
    result_json       JSONB       NOT NULL,
    validation_status VARCHAR(32) NOT NULL,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_invoice_extraction_org_id UNIQUE (organization_id, id),
    CONSTRAINT fk_extraction_invoice_same_org
        FOREIGN KEY (organization_id, invoice_id) REFERENCES invoice (organization_id, id),
    CONSTRAINT fk_extraction_document_same_org
        FOREIGN KEY (organization_id, document_id) REFERENCES document (organization_id, id),
    CONSTRAINT chk_extraction_validation_status CHECK (validation_status IN ('VALID', 'PARTIAL', 'INVALID'))
);

CREATE TABLE invoice_field_evidence (
    id                    UUID PRIMARY KEY,
    organization_id       UUID         NOT NULL,
    invoice_extraction_id UUID         NOT NULL,
    field_path            VARCHAR(255) NOT NULL,
    page_number           INTEGER,
    evidence_text         TEXT,
    bounding_box_json     JSONB,
    confidence_value      NUMERIC(5, 4),
    confidence_source     VARCHAR(64),
    CONSTRAINT fk_field_evidence_extraction_same_org
        FOREIGN KEY (organization_id, invoice_extraction_id) REFERENCES invoice_extraction (organization_id, id)
);

--changeset invoiceiq:010-validation-duplicate-and-tax-rules
CREATE TABLE tax_rule (
    id                UUID PRIMARY KEY,
    country_code      CHAR(2)       NOT NULL,
    tax_scheme_code   VARCHAR(32)   NOT NULL,
    tax_type_code     VARCHAR(32)   NOT NULL,
    jurisdiction_code VARCHAR(64),
    tax_rate          NUMERIC(9, 6) NOT NULL,
    currency_code     CHAR(3)       NOT NULL,
    rounding_mode     VARCHAR(32)   NOT NULL DEFAULT 'HALF_UP',
    effective_from    DATE          NOT NULL,
    effective_to      DATE,
    rule_set_version  VARCHAR(64)   NOT NULL,
    is_active         BOOLEAN       NOT NULL DEFAULT TRUE,
    created_at        TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    updated_at        TIMESTAMPTZ   NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_tax_rule_lookup ON tax_rule (country_code, tax_scheme_code, is_active, effective_from);

CREATE TABLE validation_run (
    id               UUID PRIMARY KEY,
    organization_id  UUID        NOT NULL,
    invoice_id       UUID        NOT NULL,
    rule_set_version VARCHAR(64) NOT NULL,
    run_status       VARCHAR(32) NOT NULL,
    started_at       TIMESTAMPTZ NOT NULL,
    completed_at     TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_validation_run_org_id UNIQUE (organization_id, id),
    CONSTRAINT fk_validation_run_invoice_same_org
        FOREIGN KEY (organization_id, invoice_id) REFERENCES invoice (organization_id, id),
    CONSTRAINT chk_validation_run_status CHECK (run_status IN ('PASSED', 'FAILED_WITH_FINDINGS'))
);

CREATE TABLE validation_finding (
    id                  UUID PRIMARY KEY,
    organization_id     UUID         NOT NULL,
    validation_run_id   UUID         NOT NULL,
    rule_code           VARCHAR(64)  NOT NULL,
    severity            VARCHAR(16)  NOT NULL,
    finding_status      VARCHAR(32)  NOT NULL DEFAULT 'OPEN',
    message             VARCHAR(512) NOT NULL,
    expected_value_json JSONB,
    actual_value_json   JSONB,
    resolved_by         UUID         REFERENCES user_account (id),
    resolved_at         TIMESTAMPTZ,
    CONSTRAINT fk_validation_finding_run_same_org
        FOREIGN KEY (organization_id, validation_run_id) REFERENCES validation_run (organization_id, id),
    CONSTRAINT chk_validation_finding_severity CHECK (severity IN ('ERROR', 'WARNING')),
    CONSTRAINT chk_validation_finding_status CHECK (finding_status IN ('OPEN', 'RESOLVED', 'OVERRIDDEN'))
);

CREATE TABLE duplicate_candidate (
    id                   UUID PRIMARY KEY,
    organization_id      UUID         NOT NULL,
    invoice_id           UUID         NOT NULL,
    candidate_invoice_id UUID         NOT NULL,
    detection_method     VARCHAR(64)  NOT NULL,
    similarity_score     NUMERIC(5, 4),
    reason_json          JSONB        NOT NULL,
    review_status        VARCHAR(32)  NOT NULL DEFAULT 'PENDING_REVIEW',
    reviewed_by          UUID         REFERENCES user_account (id),
    reviewed_at          TIMESTAMPTZ,
    created_at           TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_duplicate_pair_order CHECK (invoice_id < candidate_invoice_id),
    CONSTRAINT uq_duplicate_pair UNIQUE (organization_id, invoice_id, candidate_invoice_id),
    CONSTRAINT fk_duplicate_invoice_same_org
        FOREIGN KEY (organization_id, invoice_id) REFERENCES invoice (organization_id, id),
    CONSTRAINT fk_duplicate_candidate_same_org
        FOREIGN KEY (organization_id, candidate_invoice_id) REFERENCES invoice (organization_id, id),
    CONSTRAINT chk_duplicate_review_status CHECK (
        review_status IN ('PENDING_REVIEW', 'CONFIRMED_DUPLICATE', 'DISMISSED')
    )
);

--changeset invoiceiq:011-seed-indian-gst-demo-tax-rules
INSERT INTO tax_rule (id, country_code, tax_scheme_code, tax_type_code, jurisdiction_code, tax_rate, currency_code, rounding_mode, effective_from, rule_set_version)
VALUES
    ('10000000-0000-0000-0000-000000000001', 'IN', 'IN_GST', 'CGST', NULL, 0.025000, 'INR', 'HALF_UP', '2017-07-01', 'IN_GST_DEMO_V1'),
    ('10000000-0000-0000-0000-000000000002', 'IN', 'IN_GST', 'SGST', NULL, 0.025000, 'INR', 'HALF_UP', '2017-07-01', 'IN_GST_DEMO_V1'),
    ('10000000-0000-0000-0000-000000000003', 'IN', 'IN_GST', 'IGST', NULL, 0.050000, 'INR', 'HALF_UP', '2017-07-01', 'IN_GST_DEMO_V1'),
    ('10000000-0000-0000-0000-000000000004', 'IN', 'IN_GST', 'CGST', NULL, 0.060000, 'INR', 'HALF_UP', '2017-07-01', 'IN_GST_DEMO_V1'),
    ('10000000-0000-0000-0000-000000000005', 'IN', 'IN_GST', 'SGST', NULL, 0.060000, 'INR', 'HALF_UP', '2017-07-01', 'IN_GST_DEMO_V1'),
    ('10000000-0000-0000-0000-000000000006', 'IN', 'IN_GST', 'IGST', NULL, 0.120000, 'INR', 'HALF_UP', '2017-07-01', 'IN_GST_DEMO_V1'),
    ('10000000-0000-0000-0000-000000000007', 'IN', 'IN_GST', 'CGST', NULL, 0.090000, 'INR', 'HALF_UP', '2017-07-01', 'IN_GST_DEMO_V1'),
    ('10000000-0000-0000-0000-000000000008', 'IN', 'IN_GST', 'SGST', NULL, 0.090000, 'INR', 'HALF_UP', '2017-07-01', 'IN_GST_DEMO_V1'),
    ('10000000-0000-0000-0000-000000000009', 'IN', 'IN_GST', 'IGST', NULL, 0.180000, 'INR', 'HALF_UP', '2017-07-01', 'IN_GST_DEMO_V1'),
    ('10000000-0000-0000-0000-000000000010', 'IN', 'IN_GST', 'CGST', NULL, 0.140000, 'INR', 'HALF_UP', '2017-07-01', 'IN_GST_DEMO_V1'),
    ('10000000-0000-0000-0000-000000000011', 'IN', 'IN_GST', 'SGST', NULL, 0.140000, 'INR', 'HALF_UP', '2017-07-01', 'IN_GST_DEMO_V1'),
    ('10000000-0000-0000-0000-000000000012', 'IN', 'IN_GST', 'IGST', NULL, 0.280000, 'INR', 'HALF_UP', '2017-07-01', 'IN_GST_DEMO_V1');

--changeset invoiceiq:012-tenant-rls-slice-3
ALTER TABLE invoice_line_item ENABLE ROW LEVEL SECURITY;
ALTER TABLE invoice_line_item FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_invoice_line_item ON invoice_line_item
    USING (organization_id = NULLIF(current_setting('app.current_organization_id', true), '')::UUID)
    WITH CHECK (organization_id = NULLIF(current_setting('app.current_organization_id', true), '')::UUID);

ALTER TABLE invoice_tax ENABLE ROW LEVEL SECURITY;
ALTER TABLE invoice_tax FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_invoice_tax ON invoice_tax
    USING (organization_id = NULLIF(current_setting('app.current_organization_id', true), '')::UUID)
    WITH CHECK (organization_id = NULLIF(current_setting('app.current_organization_id', true), '')::UUID);

ALTER TABLE ai_execution ENABLE ROW LEVEL SECURITY;
ALTER TABLE ai_execution FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_ai_execution ON ai_execution
    USING (organization_id = NULLIF(current_setting('app.current_organization_id', true), '')::UUID)
    WITH CHECK (organization_id = NULLIF(current_setting('app.current_organization_id', true), '')::UUID);

ALTER TABLE invoice_extraction ENABLE ROW LEVEL SECURITY;
ALTER TABLE invoice_extraction FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_invoice_extraction ON invoice_extraction
    USING (organization_id = NULLIF(current_setting('app.current_organization_id', true), '')::UUID)
    WITH CHECK (organization_id = NULLIF(current_setting('app.current_organization_id', true), '')::UUID);

ALTER TABLE invoice_field_evidence ENABLE ROW LEVEL SECURITY;
ALTER TABLE invoice_field_evidence FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_invoice_field_evidence ON invoice_field_evidence
    USING (organization_id = NULLIF(current_setting('app.current_organization_id', true), '')::UUID)
    WITH CHECK (organization_id = NULLIF(current_setting('app.current_organization_id', true), '')::UUID);

ALTER TABLE validation_run ENABLE ROW LEVEL SECURITY;
ALTER TABLE validation_run FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_validation_run ON validation_run
    USING (organization_id = NULLIF(current_setting('app.current_organization_id', true), '')::UUID)
    WITH CHECK (organization_id = NULLIF(current_setting('app.current_organization_id', true), '')::UUID);

ALTER TABLE validation_finding ENABLE ROW LEVEL SECURITY;
ALTER TABLE validation_finding FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_validation_finding ON validation_finding
    USING (organization_id = NULLIF(current_setting('app.current_organization_id', true), '')::UUID)
    WITH CHECK (organization_id = NULLIF(current_setting('app.current_organization_id', true), '')::UUID);

ALTER TABLE duplicate_candidate ENABLE ROW LEVEL SECURITY;
ALTER TABLE duplicate_candidate FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_duplicate_candidate ON duplicate_candidate
    USING (organization_id = NULLIF(current_setting('app.current_organization_id', true), '')::UUID)
    WITH CHECK (organization_id = NULLIF(current_setting('app.current_organization_id', true), '')::UUID);
