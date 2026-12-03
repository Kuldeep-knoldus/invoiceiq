-- =============================================================================
-- InvoiceIQ Full-Schema Linked Seed Script (PostgreSQL 13+)
-- Uses gen_random_uuid() (no hardcoded UUIDs) and seeds ALL 3 roles:
--   USER, MANAGER, ADMIN
-- Default password for all seeded users: admin
-- Covers all 30 tables with linked, application-relevant data.
-- =============================================================================

BEGIN;

DO $$
DECLARE
    v_bcrypt_admin CONSTANT TEXT := '$2a$10$R5h2zDo2EKAo9NBqPfjyd.FUvsU8QBtNBQFkAO6.xdHwdhbaSbrwO';

    v_org_id          UUID := gen_random_uuid();
    v_admin_id        UUID := gen_random_uuid();
    v_user_id         UUID := gen_random_uuid();
    v_manager_id      UUID := gen_random_uuid();

    v_vendor1_id      UUID := gen_random_uuid();
    v_vendor2_id      UUID := gen_random_uuid();

    v_po1_id          UUID := gen_random_uuid();
    v_po2_id          UUID := gen_random_uuid();
    v_po1_line1_id    UUID := gen_random_uuid();
    v_po1_line2_id    UUID := gen_random_uuid();
    v_po2_line1_id    UUID := gen_random_uuid();

    v_doc1_id         UUID := gen_random_uuid();
    v_doc2_id         UUID := gen_random_uuid();
    v_doc3_id         UUID := gen_random_uuid();

    v_inv1_id         UUID := gen_random_uuid();
    v_inv2_id         UUID := gen_random_uuid();
    v_inv3_id         UUID := gen_random_uuid();

    v_inv1_line1_id   UUID := gen_random_uuid();
    v_inv1_line2_id   UUID := gen_random_uuid();
    v_inv2_line1_id   UUID := gen_random_uuid();

    v_job1_id         UUID := gen_random_uuid();
    v_job2_id         UUID := gen_random_uuid();
    v_job3_id         UUID := gen_random_uuid();

    v_ext1_id         UUID := gen_random_uuid();
    v_ext2_id         UUID := gen_random_uuid();

    v_val_run1_id     UUID := gen_random_uuid();
    v_val_run3_id     UUID := gen_random_uuid();

    v_match1_id       UUID := gen_random_uuid();

    v_policy_id       UUID := gen_random_uuid();
    v_req1_id         UUID := gen_random_uuid();
    v_req2_id         UUID := gen_random_uuid();
    v_task1_id        UUID := gen_random_uuid();
    v_task2_id        UUID := gen_random_uuid();
BEGIN
    -- Skip cleanly if this demo organization was already seeded
    IF EXISTS (SELECT 1 FROM organization WHERE slug = 'acme-retail-in') THEN
        RAISE NOTICE 'Organization acme-retail-in already exists; skipping seed.';
        RETURN;
    END IF;

    -- Set RLS tenant context for this transaction
    PERFORM set_config('app.current_organization_id', v_org_id::text, true);

    -- -------------------------------------------------------------------------
    -- 1. ORGANIZATION & ALL 3 ROLE USERS (USER, MANAGER, ADMIN)
    -- -------------------------------------------------------------------------
    INSERT INTO organization (id, name, slug, default_country_code, default_currency_code, business_timezone, status)
    VALUES (v_org_id, 'Acme Retail India Pvt Ltd', 'acme-retail-in', 'IN', 'INR', 'Asia/Kolkata', 'ACTIVE');

    INSERT INTO user_account (id, email_normalized, display_name, password_hash, identity_provider, status)
    VALUES
        (v_admin_id,   'admin@acmeretail.in',   'Aarav Mehta (Admin)',     v_bcrypt_admin, 'LOCAL', 'ACTIVE'),
        (v_manager_id, 'manager@acmeretail.in', 'Rohan Kulkarni (Manager)', v_bcrypt_admin, 'LOCAL', 'ACTIVE'),
        (v_user_id,    'user@acmeretail.in',    'Priya Nair (User)',       v_bcrypt_admin, 'LOCAL', 'ACTIVE');

    INSERT INTO organization_membership (id, organization_id, user_id, role_code, status)
    VALUES
        (gen_random_uuid(), v_org_id, v_admin_id,   'ADMIN',   'ACTIVE'),
        (gen_random_uuid(), v_org_id, v_manager_id, 'MANAGER', 'ACTIVE'),
        (gen_random_uuid(), v_org_id, v_user_id,    'USER',    'ACTIVE');

    INSERT INTO organization_setting (id, organization_id, setting_key, setting_value_json, updated_by)
    VALUES
        (gen_random_uuid(), v_org_id, 'approval.threshold', '{"autoApproveLimit": 25000, "currency": "INR", "requirePoMatch": true}'::jsonb, v_admin_id),
        (gen_random_uuid(), v_org_id, 'tax.default_regime', '{"countryCode": "IN", "schemeCode": "IN_GST"}'::jsonb, v_admin_id);

    INSERT INTO refresh_token (id, user_id, token_family_id, token_hash, expires_at, revoked_at)
    VALUES (
        gen_random_uuid(),
        v_admin_id,
        gen_random_uuid(),
        encode(gen_random_uuid()::text::bytea, 'hex') || '_seed_revoked',
        NOW() + INTERVAL '7 days',
        NOW()
    );

    -- -------------------------------------------------------------------------
    -- 2. VENDORS & TAX IDENTIFIERS
    -- -------------------------------------------------------------------------
    INSERT INTO vendor (id, organization_id, vendor_code, legal_name, display_name, country_code, default_currency_code, status)
    VALUES
        (v_vendor1_id, v_org_id, 'VND-NIMBUS', 'Nimbus Cloud India Pvt Ltd', 'Nimbus Cloud', 'IN', 'INR', 'ACTIVE'),
        (v_vendor2_id, v_org_id, 'VND-SWIFT',  'SwiftFreight Logistics LLP',   'SwiftFreight', 'IN', 'INR', 'ACTIVE');

    INSERT INTO vendor_tax_identifier (id, organization_id, vendor_id, scheme_code, identifier_value, country_code, valid_from, is_primary)
    VALUES
        (gen_random_uuid(), v_org_id, v_vendor1_id, 'IN_GSTIN', '27AABCN1234F1Z5', 'IN', DATE '2020-04-01', TRUE),
        (gen_random_uuid(), v_org_id, v_vendor2_id, 'IN_GSTIN', '29AADCS9876K1Z2', 'IN', DATE '2021-01-01', TRUE);

    -- -------------------------------------------------------------------------
    -- 3. PURCHASE ORDERS & LINE ITEMS
    -- -------------------------------------------------------------------------
    INSERT INTO purchase_order (id, organization_id, vendor_id, po_number, currency_code, order_date, valid_until, status, total_amount)
    VALUES
        (v_po1_id, v_org_id, v_vendor1_id, 'PO-2026-001', 'INR', CURRENT_DATE - 15, CURRENT_DATE + 75, 'PARTIALLY_MATCHED', 50000.0000),
        (v_po2_id, v_org_id, v_vendor2_id, 'PO-2026-002', 'INR', CURRENT_DATE - 10, CURRENT_DATE + 50, 'OPEN',              15000.0000);

    INSERT INTO purchase_order_line (id, organization_id, purchase_order_id, line_number, description, item_code, ordered_quantity, unit_price, line_total, quantity_tolerance, price_tolerance)
    VALUES
        (v_po1_line1_id, v_org_id, v_po1_id, 1, 'Cloud Compute Nodes',      'CLD-COMP-01', 10.000000,  3000.0000, 30000.0000, 0.050000, 0.050000),
        (v_po1_line2_id, v_org_id, v_po1_id, 2, 'Managed PostgreSQL Tier',  'DB-PG-02',     2.000000, 10000.0000, 20000.0000, 0.050000, 0.050000),
        (v_po2_line1_id, v_org_id, v_po2_id, 1, 'Regional Freight Transit', 'FRT-IN-01',    5.000000,  3000.0000, 15000.0000, 0.050000, 0.050000);

    -- -------------------------------------------------------------------------
    -- 4. DOCUMENTS & INVOICES (APPROVED, PENDING_APPROVAL, NEEDS_REVIEW)
    -- -------------------------------------------------------------------------
    INSERT INTO document (id, organization_id, storage_provider, bucket_name, object_key, original_filename, content_type, size_bytes, sha256_checksum, page_count, scan_status, uploaded_by)
    VALUES
        (v_doc1_id, v_org_id, 'LOCAL', 'invoiceiq-local', 'acme-retail-in/2026/inv-1001.pdf', 'nimbus-inv-1001.pdf', 'application/pdf', 142800, 'aaaa000000000000000000000000000000000000000000000000000000001001', 2, 'CLEAN', v_user_id),
        (v_doc2_id, v_org_id, 'LOCAL', 'invoiceiq-local', 'acme-retail-in/2026/inv-1002.pdf', 'swift-inv-1002.pdf',  'application/pdf',  98400, 'aaaa000000000000000000000000000000000000000000000000000000001002', 1, 'CLEAN', v_user_id),
        (v_doc3_id, v_org_id, 'LOCAL', 'invoiceiq-local', 'acme-retail-in/2026/inv-1003.pdf', 'nimbus-inv-1003.pdf', 'application/pdf', 141950, 'aaaa000000000000000000000000000000000000000000000000000000001003', 2, 'CLEAN', v_user_id);

    INSERT INTO invoice (id, organization_id, vendor_id, document_id, invoice_number, normalized_invoice_number, invoice_date, due_date, currency_code, subtotal_amount, discount_amount, tax_amount, total_amount, amount_due, status, source_type, uploaded_by, version)
    VALUES
        (v_inv1_id, v_org_id, v_vendor1_id, v_doc1_id, 'INV-2026-1001', 'INV20261001', CURRENT_DATE - 10, CURRENT_DATE + 20, 'INR', 50000.0000, 0.0000, 9000.0000, 59000.0000, 59000.0000, 'APPROVED',         'WEB_UPLOAD', v_user_id, 2),
        (v_inv2_id, v_org_id, v_vendor2_id, v_doc2_id, 'INV-2026-1002', 'INV20261002', CURRENT_DATE - 5,  CURRENT_DATE + 25, 'INR', 15000.0000, 0.0000, 2700.0000, 17700.0000, 17700.0000, 'PENDING_APPROVAL', 'WEB_UPLOAD', v_user_id, 1),
        (v_inv3_id, v_org_id, v_vendor1_id, v_doc3_id, 'INV-2026-1001', 'INV20261001', CURRENT_DATE - 1,  CURRENT_DATE + 29, 'INR', 50000.0000, 0.0000, 9000.0000, 59000.0000, 59000.0000, 'NEEDS_REVIEW',     'API_UPLOAD', v_user_id, 0);

    -- -------------------------------------------------------------------------
    -- 5. INVOICE LINE ITEMS & TAX BREAKDOWN
    -- -------------------------------------------------------------------------
    INSERT INTO invoice_line_item (id, organization_id, invoice_id, line_number, description, vendor_item_code, quantity, unit_of_measure, unit_price, discount_amount, tax_amount, line_total, purchase_order_line_id)
    VALUES
        (v_inv1_line1_id, v_org_id, v_inv1_id, 1, 'Cloud Compute Nodes',      'CLD-COMP-01', 10.000000, 'NODE',  3000.0000, 0.0000, 5400.0000, 35400.0000, v_po1_line1_id),
        (v_inv1_line2_id, v_org_id, v_inv1_id, 2, 'Managed PostgreSQL Tier',  'DB-PG-02',     2.000000, 'INST', 10000.0000, 0.0000, 3600.0000, 23600.0000, v_po1_line2_id),
        (v_inv2_line1_id, v_org_id, v_inv2_id, 1, 'Regional Freight Transit', 'FRT-IN-01',    5.000000, 'TRIP',  3000.0000, 0.0000, 2700.0000, 17700.0000, v_po2_line1_id);

    INSERT INTO invoice_tax (id, organization_id, invoice_id, invoice_line_item_id, tax_scheme_code, tax_type_code, tax_rate, taxable_amount, tax_amount, jurisdiction_code)
    VALUES
        (gen_random_uuid(), v_org_id, v_inv1_id, v_inv1_line1_id, 'IN_GST', 'CGST', 0.090000, 30000.0000, 2700.0000, 'IN-MH'),
        (gen_random_uuid(), v_org_id, v_inv1_id, v_inv1_line1_id, 'IN_GST', 'SGST', 0.090000, 30000.0000, 2700.0000, 'IN-MH'),
        (gen_random_uuid(), v_org_id, v_inv2_id, v_inv2_line1_id, 'IN_GST', 'IGST', 0.180000, 15000.0000, 2700.0000, 'IN-KA');

    -- -------------------------------------------------------------------------
    -- 6. PROCESSING JOBS, AI EXECUTIONS, EXTRACTIONS & FIELD EVIDENCE
    -- -------------------------------------------------------------------------
    INSERT INTO processing_job (id, organization_id, invoice_id, job_type, status, idempotency_key, attempt_count)
    VALUES
        (v_job1_id, v_org_id, v_inv1_id, 'INVOICE_EXTRACTION', 'COMPLETED', 'seed-idem-inv-1001', 1),
        (v_job2_id, v_org_id, v_inv2_id, 'INVOICE_EXTRACTION', 'COMPLETED', 'seed-idem-inv-1002', 1),
        (v_job3_id, v_org_id, v_inv3_id, 'INVOICE_EXTRACTION', 'COMPLETED', 'seed-idem-inv-1003', 1);

    INSERT INTO ai_execution (id, organization_id, invoice_id, processing_job_id, agent_code, provider, model_name, prompt_version, schema_version, status, started_at, completed_at, input_tokens, output_tokens)
    VALUES
        (gen_random_uuid(), v_org_id, v_inv1_id, v_job1_id, 'INVOICE_EXTRACTOR', 'google-genai', 'gemini-2.5-flash', 'v1', 'v1', 'SUCCEEDED', NOW() - INTERVAL '10 days', NOW() - INTERVAL '10 days' + INTERVAL '4 seconds', 1240, 380),
        (gen_random_uuid(), v_org_id, v_inv2_id, v_job2_id, 'INVOICE_EXTRACTOR', 'google-genai', 'gemini-2.5-flash', 'v1', 'v1', 'SUCCEEDED', NOW() - INTERVAL '5 days',  NOW() - INTERVAL '5 days' + INTERVAL '3 seconds',   980, 310);

    INSERT INTO invoice_extraction (id, organization_id, invoice_id, document_id, extractor_version, model_provider, model_name, schema_version, result_json, validation_status)
    VALUES
        (v_ext1_id, v_org_id, v_inv1_id, v_doc1_id, 'v1', 'google-genai', 'gemini-2.5-flash', 'v1', '{"invoiceNumber":"INV-2026-1001","currencyCode":"INR","totalAmount":59000.00}'::jsonb, 'VALID'),
        (v_ext2_id, v_org_id, v_inv2_id, v_doc2_id, 'v1', 'google-genai', 'gemini-2.5-flash', 'v1', '{"invoiceNumber":"INV-2026-1002","currencyCode":"INR","totalAmount":17700.00}'::jsonb, 'VALID');

    INSERT INTO invoice_field_evidence (id, organization_id, invoice_extraction_id, field_path, page_number, evidence_text, bounding_box_json, confidence_value, confidence_source)
    VALUES
        (gen_random_uuid(), v_org_id, v_ext1_id, 'invoiceNumber', 1, 'Invoice No: INV-2026-1001',   '{"x":410,"y":120,"w":140,"h":20}'::jsonb, 0.9920, 'MODEL_SCORE'),
        (gen_random_uuid(), v_org_id, v_ext1_id, 'totalAmount',   2, 'Grand Total: INR 59,000.00', '{"x":420,"y":680,"w":150,"h":24}'::jsonb, 0.9850, 'MODEL_SCORE');

    -- -------------------------------------------------------------------------
    -- 7. TAX RULES, VALIDATION & DUPLICATE CANDIDATES
    -- -------------------------------------------------------------------------
    IF NOT EXISTS (SELECT 1 FROM tax_rule WHERE country_code = 'US' AND tax_scheme_code = 'US_SALES' AND jurisdiction_code = 'US-CA') THEN
        INSERT INTO tax_rule (id, country_code, tax_scheme_code, tax_type_code, jurisdiction_code, tax_rate, currency_code, rounding_mode, effective_from, rule_set_version)
        VALUES (gen_random_uuid(), 'US', 'US_SALES', 'STATE_TAX', 'US-CA', 0.072500, 'USD', 'HALF_UP', DATE '2024-01-01', 'US_DEMO_V1');
    END IF;

    INSERT INTO validation_run (id, organization_id, invoice_id, rule_set_version, run_status, started_at, completed_at)
    VALUES
        (v_val_run1_id, v_org_id, v_inv1_id, 'IN_GST_DEMO_V1', 'PASSED',               NOW() - INTERVAL '10 days', NOW() - INTERVAL '10 days' + INTERVAL '1 second'),
        (v_val_run3_id, v_org_id, v_inv3_id, 'IN_GST_DEMO_V1', 'FAILED_WITH_FINDINGS', NOW() - INTERVAL '1 day',   NOW() - INTERVAL '1 day' + INTERVAL '1 second');

    INSERT INTO validation_finding (id, organization_id, validation_run_id, rule_code, severity, finding_status, message, expected_value_json, actual_value_json)
    VALUES (
        gen_random_uuid(),
        v_org_id,
        v_val_run3_id,
        'DUPLICATE_INVOICE_NUMBER',
        'WARNING',
        'OPEN',
        'Normalized invoice number INV20261001 matches existing approved invoice for vendor VND-NIMBUS.',
        '{"unique": true}'::jsonb,
        jsonb_build_object('matchingInvoiceId', v_inv1_id)
    );

    INSERT INTO duplicate_candidate (id, organization_id, invoice_id, candidate_invoice_id, detection_method, similarity_score, reason_json, review_status)
    VALUES (
        gen_random_uuid(),
        v_org_id,
        LEAST(v_inv1_id, v_inv3_id),
        GREATEST(v_inv1_id, v_inv3_id),
        'VENDOR_NORM_NUMBER_AMOUNT',
        0.9650,
        '{"matchedFields": ["vendorId", "normalizedInvoiceNumber", "totalAmount"]}'::jsonb,
        'PENDING_REVIEW'
    );

    -- -------------------------------------------------------------------------
    -- 8. INVOICE-TO-PO MATCHING
    -- -------------------------------------------------------------------------
    INSERT INTO invoice_po_match (id, organization_id, invoice_id, purchase_order_id, match_status, matched_amount, unmatched_amount, evaluated_at, rule_version, reviewed_by)
    VALUES (
        v_match1_id, v_org_id, v_inv1_id, v_po1_id, 'MATCHED', 50000.0000, 0.0000,
        NOW() - INTERVAL '9 days', 'PO_MATCH_V1', v_manager_id
    );

    INSERT INTO invoice_po_match_line (id, organization_id, invoice_po_match_id, invoice_line_item_id, purchase_order_line_id, matched_quantity, matched_amount, variance_amount, match_status, explanation_code)
    VALUES
        (gen_random_uuid(), v_org_id, v_match1_id, v_inv1_line1_id, v_po1_line1_id, 10.000000, 30000.0000, 0.0000, 'MATCHED', 'EXACT_ITEM_AND_AMOUNT'),
        (gen_random_uuid(), v_org_id, v_match1_id, v_inv1_line2_id, v_po1_line2_id,  2.000000, 20000.0000, 0.0000, 'MATCHED', 'EXACT_ITEM_AND_AMOUNT');

    -- -------------------------------------------------------------------------
    -- 9. APPROVAL POLICY, REQUESTS, TASKS & DECISIONS
    -- -------------------------------------------------------------------------
    INSERT INTO approval_policy (id, organization_id, name, policy_version, is_active, configuration_json)
    VALUES (v_policy_id, v_org_id, 'Standard Single-Step AP Approval', 1, TRUE, '{"steps":[{"stepNumber":1,"roleCode":"MANAGER"}]}'::jsonb);

    INSERT INTO approval_request (id, organization_id, invoice_id, policy_id, status, current_step, submitted_by, submitted_at, completed_at, version)
    VALUES
        (v_req1_id, v_org_id, v_inv1_id, v_policy_id, 'APPROVED', 1, v_user_id, NOW() - INTERVAL '9 days', NOW() - INTERVAL '8 days', 1),
        (v_req2_id, v_org_id, v_inv2_id, v_policy_id, 'PENDING',  1, v_user_id, NOW() - INTERVAL '4 days', NULL,                      0);

    INSERT INTO approval_task (id, organization_id, approval_request_id, assignee_user_id, assignee_role_code, step_number, status, due_at, version)
    VALUES
        (v_task1_id, v_org_id, v_req1_id, v_manager_id, 'MANAGER', 1, 'COMPLETED', NOW() - INTERVAL '7 days', 1),
        (v_task2_id, v_org_id, v_req2_id, v_manager_id, 'MANAGER', 1, 'PENDING',   NOW() + INTERVAL '2 days', 0);

    INSERT INTO approval_decision (id, organization_id, approval_task_id, actor_user_id, decision, reason, decided_at)
    VALUES (gen_random_uuid(), v_org_id, v_task1_id, v_manager_id, 'APPROVED', 'Matched against PO-2026-001 within tolerance.', NOW() - INTERVAL '8 days');

    -- -------------------------------------------------------------------------
    -- 10. FIELD CORRECTIONS, NOTIFICATIONS & AUDIT EVENTS
    -- -------------------------------------------------------------------------
    INSERT INTO invoice_field_correction (id, organization_id, invoice_id, field_path, previous_value_json, corrected_value_json, corrected_by, correction_reason)
    VALUES (
        gen_random_uuid(), v_org_id, v_inv1_id, 'invoiceNumber',
        '"INV-2026-1OO1"'::jsonb, '"INV-2026-1001"'::jsonb,
        v_manager_id, 'Corrected OCR O/0 confusion against source PDF.'
    );

    INSERT INTO notification (id, organization_id, recipient_user_id, notification_type, title, body, read_at)
    VALUES
        (gen_random_uuid(), v_org_id, v_manager_id, 'APPROVAL_REQUIRED', 'Invoice INV-2026-1002 awaiting approval', 'SwiftFreight Logistics LLP invoice for INR 17,700.00 requires your decision.', NULL),
        (gen_random_uuid(), v_org_id, v_user_id,    'INVOICE_APPROVED',  'Invoice INV-2026-1001 approved',          'Approved by Rohan Kulkarni against PO-2026-001.', NOW() - INTERVAL '8 days');

    INSERT INTO audit_event (id, organization_id, actor_type, actor_id, action_code, resource_type, resource_id, correlation_id, before_summary_json, after_summary_json)
    VALUES
        (gen_random_uuid(), v_org_id, 'USER', v_user_id,    'INVOICE_UPLOADED', 'INVOICE', v_inv1_id, 'corr-seed-001', NULL, '{"status":"UPLOADED"}'::jsonb),
        (gen_random_uuid(), v_org_id, 'USER', v_manager_id, 'APPROVAL_DECIDED', 'INVOICE', v_inv1_id, 'corr-seed-002', '{"status":"PENDING_APPROVAL"}'::jsonb, '{"status":"APPROVED"}'::jsonb),
        (gen_random_uuid(), v_org_id, 'USER', v_admin_id,   'AUDIT_REVIEWED',   'INVOICE', v_inv1_id, 'corr-seed-003', '{"status":"APPROVED"}'::jsonb, '{"status":"APPROVED"}'::jsonb);

    RAISE NOTICE 'Seeded Acme Retail India Pvt Ltd (org_id=%) with all 3 roles (USER, MANAGER, ADMIN) and 30 tables.', v_org_id;
END $$;

COMMIT;

-- -----------------------------------------------------------------------------
-- 11. VERIFY ROW COUNTS (sets RLS context for acme-retail-in)
-- -----------------------------------------------------------------------------
BEGIN;
SELECT set_config('app.current_organization_id', id::text, true)
FROM organization
WHERE slug = 'acme-retail-in';

SELECT table_name,
       (xpath('/row/cnt/text()', xml_count))[1]::text::int AS row_count
FROM (
    SELECT t.table_name,
           query_to_xml(format('SELECT count(*) AS cnt FROM %I.%I', t.table_schema, t.table_name), false, true, '') AS xml_count
    FROM information_schema.tables t
    WHERE t.table_schema = 'public'
      AND t.table_type = 'BASE TABLE'
      AND t.table_name NOT IN ('databasechangelog', 'databasechangeloglock')
) sub
ORDER BY table_name;

COMMIT;
