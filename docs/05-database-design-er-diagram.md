# 05 — Database Design & ER Diagram

- Product: InvoiceIQ
- Document type: Logical Data Model and PostgreSQL Design
- Status: Finalized MVP baseline (2026-11-28) — ready for Liquibase changelog authoring
- Database: PostgreSQL
- ORM: Spring Data JPA / Hibernate
- Dynamic query layer: QueryDSL
- Schema migration: Liquibase

> This document defines a logical model and implementation guidance. It is not a substitute for reviewed Liquibase changelogs (`base.sql` and incremental changesets). Exact column types, nullability, indexes, retention rules, and constraints must be validated against the final domain model before release.

## 1. Database design principles

1. PostgreSQL is the source of truth for transactional business data.
2. Use UUID primary keys for application-generated identifiers.
3. Tenant-owned rows must carry `organization_id` directly or be reachable only through a tenant-scoped parent with equivalent enforcement.
4. Enforce tenant consistency with composite foreign keys where practical, not just application convention.
5. Use `NUMERIC` / Java `BigDecimal` for all monetary values; never use floating-point types.
6. Store currency as an ISO 4217 code alongside every monetary amount or at the owning aggregate level with explicit inheritance rules.
7. Store instants as `TIMESTAMPTZ` in UTC. Keep business timezone as organization configuration.
8. Use Liquibase changelogs (`base.sql` + incremental changesets); do not use Hibernate schema auto-update in shared environments.
9. Preserve original invoice documents and immutable audit history.
10. Treat extracted/model-suggested values separately from user-confirmed values.
11. Avoid hard deletes for financial records. Define retention and anonymization policies before production.
12. Design indexes from query patterns and validate them using `EXPLAIN (ANALYZE, BUFFERS)` against representative data.

## 2. Tenancy model

### MVP choice: shared database and shared schema

Every tenant-owned business record includes `organization_id UUID NOT NULL`.

Core rules:
- `organization_id` comes from the authenticated server-side principal/context.
- A client-provided tenant identifier is never sufficient authorization.
- Every list, detail, update, delete, export, background job, AI tool, and object-storage operation is tenant-scoped.
- Tenant-owned relationships should use composite keys such as `(organization_id, vendor_id)` to prevent cross-tenant references.
- Add negative integration tests for cross-tenant access.
- Consider PostgreSQL Row-Level Security as defense in depth only after connection-pool context propagation and operational behavior are proven in tests.

### Identity versus tenant membership

A `user_account` represents a human identity and may belong to multiple organizations. `organization_membership` connects a user to an organization and stores tenant-specific role/status. Do not put a single `organization_id` on the global user row.

## 3. Naming conventions

- Tables and columns: `snake_case`, singular or plural consistently; this design uses singular table names.
- Primary key: `id UUID`.
- Tenant key: `organization_id UUID`.
- Foreign keys: `<referenced_entity>_id`.
- Timestamps: `created_at`, `updated_at`; use `TIMESTAMPTZ`.
- Soft deletion: use `archived_at` only where business policy requires it; do not add soft-delete columns indiscriminately.
- Statuses: use constrained values (PostgreSQL enum or `VARCHAR` plus `CHECK`); choose one approach consistently. For frequently evolving workflow states, a checked `VARCHAR` can be easier to migrate.
- Amounts: `NUMERIC(19,4)` as a general storage baseline, with currency-specific rounding applied in domain logic. Confirm precision/scale against supported currencies and use cases.

## 4. Logical entity catalogue

### 4.1 Identity and organization

| Table | Purpose | Important columns |
|---|---|---|
| `user_account` | Global user identity | `id`, `email_normalized`, `display_name`, `identity_provider`, `provider_subject`, `status`, timestamps |
| `organization` | Tenant/company | `id`, `name`, `slug`, `default_country_code`, `default_currency_code`, `business_timezone`, `status`, timestamps |
| `organization_membership` | User membership in a tenant | `id`, `organization_id`, `user_id`, `role_code`, `status`, `joined_at` |
| `organization_setting` | Tenant-specific settings | `id`, `organization_id`, `setting_key`, `setting_value_json`, `updated_by`, timestamps |
| `refresh_token` | Opaque refresh token rotation & revocation (ADR-003) | `id`, `user_id`, `token_family_id`, `token_hash`, `expires_at`, `revoked_at`, `created_at` |

Constraints:
- Unique `user_account.email_normalized` if email is the chosen unique identity.
- Unique `organization.slug`.
- Unique `(organization_id, user_id)` on membership.
- Unique `(organization_id, setting_key)` on settings.
- `provider_subject` uniqueness should be scoped to identity provider, e.g. unique `(identity_provider, provider_subject)`.

Roles listed in the PRD are initial role codes. Authorization must be enforced in Spring Security/service methods, not merely by hiding UI controls. If custom permissions become necessary, introduce normalized role/permission tables through an ADR.

### 4.2 Vendor master

| Table | Purpose | Important columns |
|---|---|---|
| `vendor` | Vendor master record | `id`, `organization_id`, `vendor_code`, `legal_name`, `display_name`, `country_code`, `default_currency_code`, `status`, timestamps |
| `vendor_tax_identifier` | Vendor tax registrations | `id`, `organization_id`, `vendor_id`, `scheme_code`, `identifier_value`, `country_code`, `valid_from`, `valid_to`, `is_primary` |
| `vendor_contact` | Optional vendor contact details | `id`, `organization_id`, `vendor_id`, `name`, `email`, `phone`, `contact_type` |

Do not store vendor bank account details in the MVP unless a defined requirement exists. If later required, classify it as highly sensitive data, restrict access, encrypt/tokenize appropriately, and audit every read/write.

Suggested constraints:
- Unique `(organization_id, vendor_code)` when vendor codes are supplied.
- Composite FK `(organization_id, vendor_id)` from child tables to `vendor(organization_id, id)`.
- Index normalized tax identifier by `(organization_id, scheme_code, identifier_value)`; consider effective dates and uniqueness rules carefully because registrations can change over time.

### 4.3 Documents and invoices

| Table | Purpose | Important columns |
|---|---|---|
| `document` | Uploaded original or derived file metadata | `id`, `organization_id`, `storage_provider`, `bucket_name`, `object_key`, `original_filename`, `content_type`, `size_bytes`, `sha256_checksum`, `page_count`, `scan_status`, `uploaded_by`, `created_at` |
| `invoice` | Invoice business aggregate | `id`, `organization_id`, `vendor_id`, `document_id`, `invoice_number`, `normalized_invoice_number`, `invoice_date`, `due_date`, `currency_code`, `subtotal_amount`, `discount_amount`, `tax_amount`, `total_amount`, `amount_due`, `status`, `source_type`, `version`, timestamps |
| `invoice_line_item` | Invoice item rows | `id`, `organization_id`, `invoice_id`, `line_number`, `description`, `vendor_item_code`, `quantity`, `unit_of_measure`, `unit_price`, `discount_amount`, `tax_amount`, `line_total`, `purchase_order_line_id` nullable |
| `invoice_tax` | Tax components at header or line level | `id`, `organization_id`, `invoice_id`, `invoice_line_item_id` nullable, `tax_scheme_code`, `tax_type_code`, `tax_rate`, `taxable_amount`, `tax_amount`, `jurisdiction_code` |
| `invoice_extraction` | Versioned extraction result | `id`, `organization_id`, `invoice_id`, `document_id`, `extractor_version`, `model_provider`, `model_name`, `schema_version`, `result_json`, `validation_status`, `created_at` |
| `invoice_field_evidence` | Provenance for extracted fields | `id`, `organization_id`, `invoice_extraction_id`, `field_path`, `page_number`, `evidence_text`, `bounding_box_json`, `confidence_value`, `confidence_source` |
| `invoice_field_correction` | Human correction/confirmation | `id`, `organization_id`, `invoice_id`, `field_path`, `previous_value_json`, `corrected_value_json`, `corrected_by`, `correction_reason`, `created_at` |

Invoice design notes:
- Keep the uploaded file record separate from invoice business data.
- `invoice.document_id` may identify the primary source document; use a join table if one invoice can have multiple supporting documents.
- Consider `invoice_document` join table if credit notes, attachments, and revised documents are in MVP scope.
- Preserve each extraction attempt in `invoice_extraction`; do not overwrite history.
- Persist normalized, validated business fields in invoice tables, not only in opaque JSON.
- Store the raw model response only if justified by privacy, access, and retention requirements.
- `confidence_value` is nullable and must not be populated with invented values. Evidence references are more important than a model-generated score.
- Use `NUMERIC` and `BigDecimal` for quantity/prices/amounts where fractional values are valid.
- Decide whether header totals are extracted values, calculated values, or both. Prefer storing source-reported values separately from system-calculated totals if reconciliation is important.

Important duplicate policy:
- Do not add a unique constraint on `(organization_id, vendor_id, normalized_invoice_number)` that prevents a suspected duplicate from being recorded. Duplicate submissions must be retained and flagged for review.
- Use an idempotency key for upload/processing request deduplication, distinct from business duplicate detection.
- Add an index on `(organization_id, vendor_id, normalized_invoice_number)` for candidate lookup.

### 4.4 Purchase orders and matching

| Table | Purpose | Important columns |
|---|---|---|
| `purchase_order` | Purchase order header | `id`, `organization_id`, `vendor_id`, `po_number`, `currency_code`, `order_date`, `valid_until`, `status`, `total_amount`, timestamps |
| `purchase_order_line` | PO line items | `id`, `organization_id`, `purchase_order_id`, `line_number`, `description`, `item_code`, `ordered_quantity`, `unit_price`, `line_total`, `quantity_tolerance`, `price_tolerance` |
| `invoice_po_match` | Match assessment header | `id`, `organization_id`, `invoice_id`, `purchase_order_id`, `match_status`, `matched_amount`, `unmatched_amount`, `evaluated_at`, `rule_version`, `reviewed_by` |
| `invoice_po_match_line` | Line-level match detail | `id`, `organization_id`, `invoice_po_match_id`, `invoice_line_item_id`, `purchase_order_line_id`, `matched_quantity`, `matched_amount`, `variance_amount`, `match_status`, `explanation_code` |

Rules:
- A purchase order can be matched across multiple invoices if partial invoicing is supported.
- A single invoice may reference multiple purchase orders only if the product requirements explicitly allow it.
- Matching tolerances must be organization-configurable and versioned.
- Matching result is a recommendation/assessment; exceptions require review.
- Add composite FKs to ensure invoice, PO, and match records belong to the same organization.

### 4.5 Validation and duplicate investigation

| Table | Purpose | Important columns |
|---|---|---|
| `validation_run` | One execution of validation rules | `id`, `organization_id`, `invoice_id`, `rule_set_version`, `run_status`, `started_at`, `completed_at` |
| `validation_finding` | Individual rule result | `id`, `organization_id`, `validation_run_id`, `rule_code`, `severity`, `finding_status`, `message`, `expected_value_json`, `actual_value_json`, `resolved_by`, `resolved_at` |
| `duplicate_candidate` | Potential duplicate pair | `id`, `organization_id`, `invoice_id`, `candidate_invoice_id`, `detection_method`, `similarity_score`, `reason_json`, `review_status`, `reviewed_by`, `reviewed_at` |
| `tax_rule` | Versioned, effective-dated tax rules (ADR-009) | `id`, `country_code`, `tax_scheme_code`, `tax_type_code`, `jurisdiction_code`, `tax_rate`, `currency_code`, `rounding_mode`, `effective_from`, `effective_to`, `rule_set_version`, `is_active`, timestamps |

Duplicate detection must be non-destructive. Add a check/ordering rule so the same pair is stored once (for example, always store lower UUID in `invoice_id` and higher UUID in `candidate_invoice_id`, or use a normalized pair key). Do not treat a similarity score as proof.

### 4.6 Approval workflow

| Table | Purpose | Important columns |
|---|---|---|
| `approval_policy` | Organization approval policy | `id`, `organization_id`, `name`, `policy_version`, `is_active`, `configuration_json`, timestamps |
| `approval_request` | Approval workflow instance | `id`, `organization_id`, `invoice_id`, `policy_id`, `status`, `current_step`, `submitted_at`, `completed_at` |
| `approval_task` | Work assigned to an approver/role | `id`, `organization_id`, `approval_request_id`, `assignee_user_id` nullable, `assignee_role_code` nullable, `step_number`, `status`, `due_at` |
| `approval_decision` | Immutable approval/rejection decision | `id`, `organization_id`, `approval_task_id`, `actor_user_id`, `decision`, `reason`, `decided_at` |

Approval rules:
- Enforce separation of duties in application logic and test it.
- A user must be an active member of the organization and eligible for the task.
- The server must enforce invoice state and task state before accepting a decision.
- Use optimistic locking or an equivalent concurrency control to prevent double decisions.
- Do not allow runtime AI agents to create approval decisions.
- Store policy version/configuration snapshot or immutable policy reference so historical decisions remain explainable after policy changes.

### 4.7 Processing jobs and outbox

| Table | Purpose | Important columns |
|---|---|---|
| `processing_job` | Durable invoice processing work item | `id`, `organization_id`, `invoice_id`, `job_type`, `status`, `idempotency_key`, `attempt_count`, `max_attempts`, `available_at`, `locked_at`, `locked_by`, `last_error_code`, `last_error_summary`, `created_at`, `updated_at` |
| `processing_stage` | Stage execution status | `id`, `organization_id`, `processing_job_id`, `stage_code`, `status`, `attempt_count`, `started_at`, `completed_at`, `result_reference`, `error_code` |
| `outbox_event` | Transactional event record | `id`, `organization_id`, `aggregate_type`, `aggregate_id`, `event_type`, `payload_json`, `created_at`, `published_at`, `publish_attempts` |

Processing rules:
- Create business state and durable job/outbox record in the same database transaction.
- A worker claims jobs safely (e.g. PostgreSQL row locking with `SKIP LOCKED`, or a carefully tested lease strategy).
- External AI/storage calls occur outside long database transactions.
- Use unique `(organization_id, idempotency_key)` for request idempotency.
- Define retryable versus permanent error categories.
- Use a recovery process for expired leases and exhausted retries.
- `outbox_event` is optional if the chosen worker polls `processing_job` directly; do not implement both without a clear need.
- Spring Application Events may be used for in-process notifications but are not durable job storage.

### 4.8 AI execution and retrieval

| Table | Purpose | Important columns |
|---|---|---|
| `ai_execution` | Agent/model task execution metadata | `id`, `organization_id`, `invoice_id` nullable, `processing_job_id` nullable, `agent_code`, `provider`, `model_name`, `prompt_version`, `schema_version`, `status`, `started_at`, `completed_at`, `input_tokens`, `output_tokens`, `estimated_cost`, `error_category` |
| `ai_tool_execution` | Tool call audit metadata | `id`, `organization_id`, `ai_execution_id`, `tool_name`, `actor_user_id` nullable, `input_summary_json`, `output_summary_json`, `status`, `duration_ms`, `created_at` |
| `document_chunk` | Optional chunked text for retrieval | `id`, `organization_id`, `document_id`, `chunk_index`, `page_number`, `content_text`, `content_hash`, `embedding` (pgvector), timestamps |

Notes:
- AI execution records should store operational metadata, not unrestricted sensitive prompt/document payloads.
- Store token/cost values only when provider usage data is available.
- Restrict access to tool execution details.
- `document_chunk` and embeddings are optional; do not vectorize every invoice by default. Define a clear retrieval use case and retention policy first.
- Embeddings must be tenant-scoped and deleted/retained consistently with source documents.
- Confirm pgvector extension availability and supported version in the selected Cloud SQL region/tier before relying on it.

### 4.9 Audit and notifications

| Table | Purpose | Important columns |
|---|---|---|
| `audit_event` | Append-oriented record of important actions | `id`, `organization_id`, `actor_type`, `actor_id`, `action_code`, `resource_type`, `resource_id`, `correlation_id`, `before_summary_json`, `after_summary_json`, `created_at` |
| `notification` | User notification | `id`, `organization_id`, `recipient_user_id`, `notification_type`, `title`, `body`, `read_at`, `created_at` |

Audit rules:
- Audit events should be append-only to the application role; corrections should be new events, not edits to history.
- Do not put secrets, full invoice text, bank details, or unnecessary personal data in audit payloads.
- Audit critical uploads, edits, corrections, validation overrides, approval decisions, policy changes, exports, and privileged access.
- Audit records are not a substitute for application logs or AI execution traces.

## 5. Entity relationship diagram

The following Mermaid ER diagram is a logical overview. It omits some columns for readability. Composite tenant-aware foreign keys should be implemented in the physical schema even where Mermaid shows a simplified relationship.

```mermaid
erDiagram
    ORGANIZATION ||--o{ ORGANIZATION_MEMBERSHIP : has
    USER_ACCOUNT ||--o{ ORGANIZATION_MEMBERSHIP : joins
    ORGANIZATION ||--o{ ORGANIZATION_SETTING : configures

    ORGANIZATION ||--o{ VENDOR : owns
    VENDOR ||--o{ VENDOR_TAX_IDENTIFIER : has
    VENDOR ||--o{ VENDOR_CONTACT : has

    ORGANIZATION ||--o{ DOCUMENT : stores
    ORGANIZATION ||--o{ INVOICE : owns
    VENDOR ||--o{ INVOICE : supplies
    DOCUMENT ||--o{ INVOICE : source_for
    INVOICE ||--o{ INVOICE_LINE_ITEM : contains
    INVOICE ||--o{ INVOICE_TAX : has
    INVOICE_LINE_ITEM ||--o{ INVOICE_TAX : may_have
    INVOICE ||--o{ INVOICE_EXTRACTION : extracted_as
    INVOICE_EXTRACTION ||--o{ INVOICE_FIELD_EVIDENCE : cites
    INVOICE ||--o{ INVOICE_FIELD_CORRECTION : corrected

    ORGANIZATION ||--o{ PURCHASE_ORDER : owns
    VENDOR ||--o{ PURCHASE_ORDER : receives
    PURCHASE_ORDER ||--o{ PURCHASE_ORDER_LINE : contains
    INVOICE ||--o{ INVOICE_PO_MATCH : assessed_by
    PURCHASE_ORDER ||--o{ INVOICE_PO_MATCH : matched_to
    INVOICE_PO_MATCH ||--o{ INVOICE_PO_MATCH_LINE : details

    INVOICE ||--o{ VALIDATION_RUN : validated_by
    VALIDATION_RUN ||--o{ VALIDATION_FINDING : reports
    INVOICE ||--o{ DUPLICATE_CANDIDATE : duplicate_pair

    ORGANIZATION ||--o{ APPROVAL_POLICY : defines
    INVOICE ||--o{ APPROVAL_REQUEST : enters
    APPROVAL_POLICY ||--o{ APPROVAL_REQUEST : governs
    APPROVAL_REQUEST ||--o{ APPROVAL_TASK : creates
    APPROVAL_TASK ||--o{ APPROVAL_DECISION : records

    INVOICE ||--o{ PROCESSING_JOB : processed_by
    PROCESSING_JOB ||--o{ PROCESSING_STAGE : contains
    PROCESSING_JOB ||--o{ AI_EXECUTION : invokes
    AI_EXECUTION ||--o{ AI_TOOL_EXECUTION : calls
    DOCUMENT ||--o{ DOCUMENT_CHUNK : indexed_as

    ORGANIZATION ||--o{ AUDIT_EVENT : records
    ORGANIZATION ||--o{ NOTIFICATION : sends
    USER_ACCOUNT ||--o{ NOTIFICATION : receives

    ORGANIZATION {
      uuid id PK
      varchar name
      varchar slug UK
      char default_country_code
      char default_currency_code
      varchar business_timezone
      varchar status
    }
    USER_ACCOUNT {
      uuid id PK
      varchar email_normalized UK
      varchar identity_provider
      varchar provider_subject
      varchar status
    }
    ORGANIZATION_MEMBERSHIP {
      uuid id PK
      uuid organization_id FK
      uuid user_id FK
      varchar role_code
      varchar status
    }
    VENDOR {
      uuid id PK
      uuid organization_id FK
      varchar legal_name
      varchar vendor_code
      char country_code
    }
    DOCUMENT {
      uuid id PK
      uuid organization_id FK
      varchar object_key
      varchar content_type
      bigint size_bytes
      varchar sha256_checksum
    }
    INVOICE {
      uuid id PK
      uuid organization_id FK
      uuid vendor_id FK
      uuid document_id FK
      varchar invoice_number
      date invoice_date
      date due_date
      char currency_code
      numeric total_amount
      varchar status
      integer version
    }
    INVOICE_LINE_ITEM {
      uuid id PK
      uuid organization_id FK
      uuid invoice_id FK
      integer line_number
      numeric quantity
      numeric unit_price
      numeric line_total
    }
    PURCHASE_ORDER {
      uuid id PK
      uuid organization_id FK
      uuid vendor_id FK
      varchar po_number
      char currency_code
      numeric total_amount
    }
    APPROVAL_REQUEST {
      uuid id PK
      uuid organization_id FK
      uuid invoice_id FK
      uuid policy_id FK
      varchar status
    }
    PROCESSING_JOB {
      uuid id PK
      uuid organization_id FK
      uuid invoice_id FK
      varchar job_type
      varchar status
      varchar idempotency_key
      integer attempt_count
    }
    AI_EXECUTION {
      uuid id PK
      uuid organization_id FK
      uuid processing_job_id FK
      varchar agent_code
      varchar provider
      varchar model_name
      varchar status
    }
    AUDIT_EVENT {
      uuid id PK
      uuid organization_id FK
      varchar actor_type
      varchar action_code
      varchar resource_type
      uuid resource_id
      timestamptz created_at
    }
```

## 6. Key constraints and indexes

The final DDL should include, at minimum:

### Tenant-safe relationships
For tenant-owned parent tables, create a unique key on `(organization_id, id)` and reference it from tenant-owned child tables using composite foreign keys.

Example concept:
```sql
ALTER TABLE vendor
    ADD CONSTRAINT uq_vendor_org_id UNIQUE (organization_id, id);

ALTER TABLE invoice
    ADD CONSTRAINT fk_invoice_vendor_same_org
    FOREIGN KEY (organization_id, vendor_id)
    REFERENCES vendor (organization_id, id);
```

This is defense in depth against cross-tenant references.

### Suggested indexes
- `organization_membership (user_id, status)` and unique `(organization_id, user_id)`.
- `vendor (organization_id, legal_name)` and unique `(organization_id, vendor_code)` where vendor code is not null.
- `vendor_tax_identifier (organization_id, scheme_code, identifier_value)`.
- `invoice (organization_id, status, created_at DESC)`.
- `invoice (organization_id, vendor_id, invoice_date DESC)`.
- `invoice (organization_id, normalized_invoice_number)`.
- `invoice (organization_id, due_date, status)`.
- `invoice_line_item (organization_id, invoice_id, line_number)`.
- `purchase_order (organization_id, vendor_id, po_number)`.
- `processing_job (status, available_at)` plus tenant/job lookup indexes.
- Partial index for claimable jobs, e.g. rows in `QUEUED`/`RETRY_WAIT`.
- `approval_task (organization_id, status, assignee_user_id)`.
- `audit_event (organization_id, created_at DESC)`.
- `ai_execution (organization_id, invoice_id, started_at DESC)`.

Do not create every possible index blindly. Validate write overhead, cardinality, and query plans.

## 7. Important data type guidance

| Domain value | PostgreSQL type | Java type |
|---|---|---|
| Identifier | `UUID` | `UUID` |
| Money | `NUMERIC(19,4)` baseline | `BigDecimal` |
| Tax rate | `NUMERIC(9,6)` baseline | `BigDecimal` |
| Quantity | `NUMERIC(19,6)` baseline | `BigDecimal` |
| Currency | `CHAR(3)` | `String` or value object |
| Country | `CHAR(2)` | `String` or value object |
| Business date | `DATE` | `LocalDate` |
| Timestamp | `TIMESTAMPTZ` | `Instant` / `OffsetDateTime` |
| Flexible config/evidence | `JSONB` | typed DTO + JSON mapping |
| File size | `BIGINT` | `long` |

Precision and scale must be confirmed against the currencies, quantities, and tax rules supported. Never assume all currencies have two fractional digits.

## 8. Invoice state and approval consistency

Suggested invoice states:
`UPLOADED`, `QUEUED`, `PROCESSING`, `EXTRACTED`, `VALIDATING`, `NEEDS_REVIEW`, `READY_FOR_APPROVAL`, `PENDING_APPROVAL`, `APPROVED`, `REJECTED`, `FAILED`, `CANCELLED`.

Implementation requirements:
- Define legal transitions in one domain-level state machine/policy.
- Use optimistic locking (`version`) or equivalent concurrency control.
- Check current state and actor permission inside the transaction that applies the transition.
- Persist the transition and audit event atomically.
- Never accept a state supplied by an LLM.
- Define how correction, reprocessing, rejection, and resubmission affect prior approval records.

## 9. Data retention and deletion

Before production, define retention for:
- Original uploaded documents.
- OCR/extracted text and derived files.
- Invoice and approval records.
- AI execution metadata and tool traces.
- Audit events.
- Backups and exports.
- Embeddings/document chunks.

Deleting a source document may require deleting or invalidating derived OCR text, chunks, embeddings, and caches. Legal retention obligations may prevent immediate deletion of financial records. The application must implement the approved policy, not infer it.

## 10. Migration implementation strategy (Liquibase)

Use Liquibase with a master changelog, a core `base.sql` baseline, and incremental changesets for future schema evolution:

```text
src/main/resources/db/changelog/
  db.changelog-master.yaml   # Includes base.sql first, then ordered future changesets
  base.sql                   # Formatted SQL (--liquibase formatted sql) for core MVP tables,
                             # composite tenant FKs, indexes, and PostgreSQL RLS policies
  changes/                   # Future incremental changesets (e.g. 001-*.sql / .yaml)
```

Rules:
- Never modify `base.sql` or any previously applied changeset once deployed to a shared environment; add a new changeset under `changes/` and register it in `db.changelog-master.yaml`.
- All changelogs must be verified against PostgreSQL 18+ using Testcontainers.

## 11. Repository and QueryDSL guidance

- Keep JPA entities inside the persistence adapter/module.
- Use repositories for aggregate persistence and QueryDSL query repositories for dynamic search/reporting.
- Prefer DTO projections for invoice search tables and dashboards.
- Ensure every QueryDSL query includes tenant scope from trusted application context.
- Avoid exposing Q-types to controllers or frontend-facing code.
- Avoid loading documents/blobs into JPA entities; store object keys and metadata only.
- Use explicit fetch strategies and pagination to avoid N+1 and unbounded result sets.

## 12. Required database tests

- Liquibase can create a clean schema from `db.changelog-master.yaml` (`base.sql` + changesets) on PostgreSQL 18+.
- Composite foreign keys prevent cross-tenant relationships.
- Tenant A cannot read/update/delete Tenant B invoices, vendors, documents, jobs, approvals, or AI records.
- Duplicate candidate pairs cannot be stored twice in reversed order.
- Upload idempotency prevents duplicate job creation for the same idempotency key.
- Concurrent workers cannot claim/process the same job incorrectly.
- Concurrent approvers cannot create conflicting decisions.
- Monetary calculations preserve decimal precision and configured rounding.
- Invoice state transitions reject invalid transitions.
- QueryDSL filters are tenant-scoped and pagination is stable.
- Document metadata cannot expose private object storage paths to unauthorized users.

## 13. Resolved MVP schema decisions

1. **Authentication & identity mapping (ADR-003):** Application-issued asymmetric JWT + PostgreSQL refresh token rotation; `user_account` retains `identity_provider` / `provider_subject` for future OIDC/SSO.
2. **Tenant isolation & RLS (ADR-002):** Shared PostgreSQL 18+ database/schema with `organization_id`, composite FKs, and PostgreSQL RLS defense-in-depth (`SET LOCAL app.current_organization_id`), verified with HikariCP connection-pool tests.
3. **Document cardinality (ADR-008):** Single primary source document per invoice in MVP (supporting attachments deferred to post-MVP).
4. **PO matching & partial invoicing:** Single PO per invoice with partial delivery/invoicing supported via line-item matching (`invoice_line_item.purchase_order_line_id`); multi-PO matching deferred to P1.
5. **Credit notes:** Deferred to P1.
6. **Languages, upload limits & retention (ADR-008):** English + Indian GST invoices; max 20 MB / 25 pages per PDF; 7-year default retention (configurable per organization).
7. **Tax rule model (ADR-009):** Versioned, effective-dated `tax_rule` table with Indian GST demonstration rules; authoritative review required before compliance claims.
8. **Approval policy:** Single-stage approval with configurable amount thresholds and mandatory separation of duties (uploader/reviewer cannot self-approve).
9. **Email ingestion:** Deferred to P1.
10. **Cloud SQL & pgvector (ADR-006):** Cloud SQL for PostgreSQL 18+ in `asia-south1`; enable `pgvector` only when similarity/retrieval features are activated.
11. **Durable processing (ADR-005):** PostgreSQL `processing_job` / outbox polling with `FOR UPDATE SKIP LOCKED` and lease timeouts (Cloud Tasks deferred as optional scale-up).
12. **Audit immutability & retention (ADR-008):** Append-only `audit_event` table with 7-year default retention and no hard deletes on financial/audit records.

Liquibase changelogs (`db.changelog-master.yaml`, `base.sql`, and incremental changesets) should be authored for the MVP baseline and verified against PostgreSQL 18+ using Testcontainers.
