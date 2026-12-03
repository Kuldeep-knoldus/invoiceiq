--liquibase formatted sql

--changeset invoiceiq:001-core-identity-and-organization
CREATE TABLE organization (
    id                    UUID PRIMARY KEY,
    name                  VARCHAR(255) NOT NULL,
    slug                  VARCHAR(120) NOT NULL UNIQUE,
    default_country_code  CHAR(2)      NOT NULL DEFAULT 'IN',
    default_currency_code CHAR(3)      NOT NULL DEFAULT 'INR',
    business_timezone     VARCHAR(64)  NOT NULL DEFAULT 'Asia/Kolkata',
    status                VARCHAR(32)  NOT NULL DEFAULT 'ACTIVE',
    created_at            TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at            TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_organization_status CHECK (status IN ('ACTIVE', 'SUSPENDED', 'ARCHIVED'))
);

CREATE TABLE user_account (
    id                UUID PRIMARY KEY,
    email_normalized  VARCHAR(320) NOT NULL UNIQUE,
    display_name      VARCHAR(255) NOT NULL,
    password_hash     VARCHAR(255),
    identity_provider VARCHAR(64)  NOT NULL DEFAULT 'LOCAL',
    provider_subject  VARCHAR(255),
    status            VARCHAR(32)  NOT NULL DEFAULT 'ACTIVE',
    created_at        TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at        TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_user_account_status CHECK (status IN ('ACTIVE', 'LOCKED', 'DISABLED')),
    CONSTRAINT uq_user_provider_subject UNIQUE (identity_provider, provider_subject)
);

CREATE TABLE organization_membership (
    id              UUID PRIMARY KEY,
    organization_id UUID        NOT NULL REFERENCES organization (id),
    user_id         UUID        NOT NULL REFERENCES user_account (id),
    role_code       VARCHAR(64) NOT NULL,
    status          VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    joined_at       TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_org_membership_org_user UNIQUE (organization_id, user_id),
    CONSTRAINT chk_org_membership_role CHECK (
        role_code IN ('PLATFORM_ADMIN', 'ORG_ADMIN', 'FINANCE_OPERATOR', 'REVIEWER', 'APPROVER', 'AUDITOR')
    ),
    CONSTRAINT chk_org_membership_status CHECK (status IN ('ACTIVE', 'INVITED', 'SUSPENDED', 'REMOVED'))
);

CREATE INDEX idx_org_membership_user_status ON organization_membership (user_id, status);

CREATE TABLE organization_setting (
    id                 UUID PRIMARY KEY,
    organization_id    UUID         NOT NULL REFERENCES organization (id),
    setting_key        VARCHAR(128) NOT NULL,
    setting_value_json JSONB        NOT NULL,
    updated_by         UUID         REFERENCES user_account (id),
    created_at         TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at         TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_org_setting_org_key UNIQUE (organization_id, setting_key)
);

CREATE TABLE refresh_token (
    id              UUID PRIMARY KEY,
    user_id         UUID         NOT NULL REFERENCES user_account (id),
    token_family_id UUID         NOT NULL,
    token_hash      VARCHAR(128) NOT NULL UNIQUE,
    expires_at      TIMESTAMPTZ  NOT NULL,
    revoked_at      TIMESTAMPTZ,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_refresh_token_user_family ON refresh_token (user_id, token_family_id);

--changeset invoiceiq:002-core-tenant-rls
ALTER TABLE organization_setting ENABLE ROW LEVEL SECURITY;

CREATE POLICY tenant_isolation_organization_setting ON organization_setting
    USING (organization_id = NULLIF(current_setting('app.current_organization_id', true), '')::UUID)
    WITH CHECK (organization_id = NULLIF(current_setting('app.current_organization_id', true), '')::UUID);
