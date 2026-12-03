-- =============================================================================
-- Simple 3-Account Seed Script (ADMIN, MANAGER, USER)
-- Uses gen_random_uuid() (no hardcoded UUIDs) and is safe to re-run.
--
-- Credentials:
--   admin@acmeretail.in   / admin   (ADMIN)
--   manager@acmeretail.in / manager (MANAGER)
--   user@acmeretail.in    / user    (USER)
-- =============================================================================

BEGIN;

DO $$
DECLARE
    v_org_id     UUID;
    v_admin_id   UUID;
    v_manager_id UUID;
    v_user_id    UUID;
BEGIN
    SELECT id INTO v_org_id FROM organization WHERE slug = 'acme-retail-in';
    IF v_org_id IS NULL THEN
        v_org_id := gen_random_uuid();
        INSERT INTO organization (id, name, slug, default_country_code, default_currency_code, business_timezone, status)
        VALUES (v_org_id, 'Acme Retail India Pvt Ltd', 'acme-retail-in', 'IN', 'INR', 'Asia/Kolkata', 'ACTIVE');
    END IF;

    INSERT INTO user_account (id, email_normalized, display_name, password_hash, identity_provider, status)
    VALUES (
        gen_random_uuid(),
        'admin@acmeretail.in',
        'Admin User',
        '$2a$10$B..23bYRhMn9wzCtmldLVeu4RsYAmApCtmcVckTk2jRPi9MXS4aGO',
        'LOCAL',
        'ACTIVE'
    )
    ON CONFLICT (email_normalized) DO UPDATE SET password_hash = EXCLUDED.password_hash
    RETURNING id INTO v_admin_id;

    INSERT INTO user_account (id, email_normalized, display_name, password_hash, identity_provider, status)
    VALUES (
        gen_random_uuid(),
        'manager@acmeretail.in',
        'Manager User',
        '$2a$10$7Hv4h02gSKhhosAWLquB9O6QeoprZle2ynVVk.5CmiiX79H7D6YbK',
        'LOCAL',
        'ACTIVE'
    )
    ON CONFLICT (email_normalized) DO UPDATE SET password_hash = EXCLUDED.password_hash
    RETURNING id INTO v_manager_id;

    INSERT INTO user_account (id, email_normalized, display_name, password_hash, identity_provider, status)
    VALUES (
        gen_random_uuid(),
        'user@acmeretail.in',
        'Standard User',
        '$2a$10$SgXEW4yREQao3Y/G7s07nONgKZRDU/S/xMG8wlPo1z4GAwu1p97ky',
        'LOCAL',
        'ACTIVE'
    )
    ON CONFLICT (email_normalized) DO UPDATE SET password_hash = EXCLUDED.password_hash
    RETURNING id INTO v_user_id;

    INSERT INTO organization_membership (id, organization_id, user_id, role_code, status)
    VALUES
        (gen_random_uuid(), v_org_id, v_admin_id,   'ADMIN',   'ACTIVE'),
        (gen_random_uuid(), v_org_id, v_manager_id, 'MANAGER', 'ACTIVE'),
        (gen_random_uuid(), v_org_id, v_user_id,    'USER',    'ACTIVE')
    ON CONFLICT (organization_id, user_id) DO UPDATE SET role_code = EXCLUDED.role_code;
END $$;

COMMIT;
