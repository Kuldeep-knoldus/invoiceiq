# 01 — Product Requirements & Expectations

- Product: InvoiceIQ
- Document type: Product Requirements Document (PRD)
- Status: Finalized MVP baseline (2026-11-28)
- Audience: Product owner, business stakeholders, engineering team, QA, security reviewers, AI coding agents

## 1. Product summary

InvoiceIQ is a multi-tenant, AI-assisted Accounts Payable (AP) platform. It helps organizations receive vendor invoices, extract invoice data, validate it against configurable business rules, identify potential duplicates, match invoices to purchase orders, and route exceptions through controlled human approval workflows.

The product is an assistive workflow system. It is not an autonomous payment platform, accounting ledger, tax filing system, or replacement for professional tax/accounting advice.

## 2. Problem statement

Finance teams often process invoices received as PDFs, scans, images, or email attachments. Manual entry and checking can create delays, rework, duplicate processing, poor visibility, and avoidable errors.

InvoiceIQ aims to:
- Reduce manual data-entry effort.
- Improve the consistency and traceability of invoice checks.
- Identify exceptions earlier.
- Improve visibility into invoice and approval status.
- Provide evidence-linked AI extraction and explanations.
- Preserve human control over financial decisions.

No specific time or cost savings may be claimed until measured in a pilot using an agreed baseline.

## 3. Product goals

### MVP goals
1. Securely onboard organizations and users.
2. Upload and store invoice documents.
3. Extract structured invoice header, tax, and line-item data.
4. Show source evidence and confidence/uncertainty for extracted fields.
5. Run deterministic validation rules.
6. Flag potential duplicate invoices.
7. Support purchase-order matching for supported scenarios.
8. Route invoices to a configurable human review/approval process.
9. Maintain a searchable invoice register and audit trail.
10. Provide basic operational dashboards and reports.

### Non-goals for MVP
- Initiating or executing bank payments.
- Filing GST returns, VAT returns, or other tax submissions.
- Providing legal, tax, or accounting advice.
- Replacing a full ERP, general ledger, procurement suite, or accounting package.
- Autonomous invoice approval or rejection by an LLM.
- Universal support for every country, tax regime, invoice format, or language.
- Unsupervised model training on customer documents.
- Kafka-based event streaming or Redis-based caching/queues without an approved need.

## 4. Target customers and users

Potential customer segments:
- Small and medium-sized businesses.
- Finance and Accounts Payable teams.
- Accounting and bookkeeping firms.
- Shared-service and outsourcing teams.
- Enterprises with recurring vendor invoice volumes.

Initial market approach:
- Use Indian GST invoices as the first realistic demonstration dataset and rule configuration.
- Design country and tax configuration boundaries so other jurisdictions can be added deliberately.
- Do not advertise international tax compliance until jurisdiction-specific rules have been researched, implemented, tested, and reviewed.

### User roles
- `PLATFORM_ADMIN`: manages platform-level configuration and tenant lifecycle; cannot casually access tenant financial data.
- `ORG_ADMIN`: manages an organization's users, roles, vendors, and configuration.
- `FINANCE_OPERATOR`: uploads and maintains invoices and purchase orders.
- `REVIEWER`: reviews extraction and validation exceptions.
- `APPROVER`: approves or rejects invoices within assigned authority.
- `AUDITOR`: read-only access to permitted records and audit history.

Role names are provisional. In the MVP implementation (`Role.java`), tenant roles are mapped to `USER`, `MANAGER`, and `ADMIN`, enforced server-side via explicit authorization policies rather than UI-only hiding.

## 5. Core user journeys

### Journey A — Upload and process an invoice
1. An authorized user uploads a PDF or image.
2. The backend validates file type, size, and security constraints.
3. The original file is stored in private object storage (`LOCAL_FS` for local MVP, Cloud Storage in GCP).
4. An invoice record and durable processing job are created.
5. A worker retrieves the document and invokes extraction (with 3-stage classification: valid invoice check, extraction, and validation).
6. Non-invoice or structurally invalid documents transition to `FAILED` and trigger an `INVOICE_INVALID` notification; missing/uncertain fields route to `NEEDS_REVIEW` with a notification; valid invoices route to `READY_FOR_APPROVAL`.
7. Users can inspect the source PDF/image side-by-side with structured extraction results via `GET /api/v1/invoices/{invoiceId}/document` and resolve exceptions.

### Journey B — Create purchase order & match invoice
1. A finance operator or admin creates a purchase order with line items.
2. In addition to supporting manual vendor invoice matching, creating a purchase order in the MVP generates a `NEEDS_REVIEW` PDF invoice (`INV-<poNumber>.pdf`), auto-matches it against the PO, and notifies the creator.
3. Matching compares vendor, currency, item descriptions/codes, quantities, unit prices, tax, and configured tolerances.
4. Unmatched or out-of-tolerance results become exceptions.
5. A reviewer records a resolution with an audit trail.

### Journey C — Approve an invoice
1. A validated invoice enters the configured approval workflow.
2. The system determines eligible approvers from organization policy.
3. An approver reviews invoice data, source document, validation results, and matching results.
4. The approver approves or rejects with an optional/required reason according to policy.
5. The state transition and actor are recorded.
6. Approval does not trigger payment in the MVP.

### Journey D — Ask a financial question
1. An authorized user asks a question about their organization's invoices.
2. The assistant interprets the request and uses approved, tenant-scoped read tools.
3. The backend executes validated queries and returns factual results.
4. The assistant summarizes the returned data and clearly identifies the date range and filters used.
5. The assistant must not invent values or access another tenant's data.

## 6. Functional requirements

Priority definitions: P0 = required for MVP; P1 = desirable after core workflow; P2 = future.

### Identity and organization
- FR-001 (P0): Users can authenticate using the configured secure authentication flow.
- FR-002 (P0): Each business record is associated with an organization/tenant.
- FR-003 (P0): Organization membership and role assignments are enforced server-side.
- FR-004 (P0): A user's tenant context is derived from trusted authentication/session context, never accepted solely from a client-supplied tenant ID.
- FR-005 (P1): Organization administrators can invite, deactivate, and manage users.

### Invoice and document management
- FR-010 (P0): Authorized users can upload supported PDF, JPEG, and PNG invoice files.
- FR-011 (P0): The system validates file size, extension, MIME type, and file signature where feasible.
- FR-012 (P0): Files are stored in private Google Cloud Storage buckets; access is mediated through backend authorization and short-lived signed URLs where appropriate.
- FR-013 (P0): Users can list, filter, sort, view, and inspect invoices within their tenant.
- FR-014 (P0): Original documents are immutable after upload; replacements create a new document version and audit event.
- FR-015 (P0): Invoice metadata and document lifecycle are tracked separately.

### Extraction
- FR-020 (P0): The extraction service returns schema-constrained structured data.
- FR-021 (P0): Extracted header fields include vendor identity, invoice number, invoice date, due date, currency, subtotal, tax totals, and gross total where present.
- FR-022 (P0): Extracted line items include description, quantity, unit, unit price, discount, tax, and line total where present.
- FR-023 (P0): Tax components and jurisdiction-specific identifiers are represented without assuming every country uses GST.
- FR-024 (P0): Each extracted field stores provenance/evidence such as page number and text/region reference where supported.
- FR-025 (P0): Unreadable, missing, ambiguous, or low-confidence values are explicitly marked for review; the model must not guess.
- FR-026 (P0): Model output is validated against application schemas and business constraints before persistence.
- FR-027 (P1): Users can correct extracted values; corrections are audited and distinguish human-confirmed values from model suggestions.

### Validation and duplicate detection
- FR-030 (P0): Deterministic validation checks required fields, date ordering, currency consistency, arithmetic totals, and configured tax calculations.
- FR-031 (P0): Monetary arithmetic uses decimal types and currency-aware precision; never binary floating-point.
- FR-032 (P0): Validation results include rule identifier, severity, message, observed values, and resolution status.
- FR-033 (P0): Duplicate detection identifies exact and likely duplicates using tenant-scoped vendor/invoice identifiers and supporting signals.
- FR-034 (P0): Duplicate detection creates a reviewable warning; it does not silently delete or reject records.
- FR-035 (P1): Similarity-based document matching may supplement deterministic duplicate keys, but cannot be the sole basis for irreversible action.

### Purchase order matching
- FR-040 (P0): Users can create and manage purchase orders and line items.
- FR-041 (P0): Matching compares vendor, currency, quantities, unit prices, line totals, and tax as applicable.
- FR-042 (P0): Matching tolerances are configurable by organization and currency/category where appropriate.
- FR-043 (P0): Match results include matched, partially matched, unmatched, and out-of-tolerance outcomes.
- FR-044 (P0): Every mismatch is explainable and reviewable.

### Approval and audit
- FR-050 (P0): Invoice state transitions follow a defined state machine.
- FR-051 (P0): Approval policies define eligible roles/approvers and any required separation of duties.
- FR-052 (P0): Separation of duties prohibits users from approving their own uploaded/submitted invoice by default; in the MVP, an `ADMIN` may perform an explicit `forceOverride` approval only with a mandatory reason, recorded as `APPROVAL_ADMIN_OVERRIDE` in the audit trail.
- FR-053 (P0): Approval/rejection records actor, timestamp, decision, and reason.
- FR-054 (P0): Critical actions are recorded in an append-oriented audit trail.
- FR-055 (P0): AI agents cannot grant permissions, alter approval policy, approve invoices, or initiate payment.

### Reporting and assistant
- FR-060 (P0): Dashboard shows invoice counts and totals by status, with explicit date range and currency context.
- FR-061 (P0): Reports are tenant-scoped and based on database-derived figures.
- FR-062 (P1): Natural-language assistant answers questions using authorized backend tools and verified query results.
- FR-063 (P1): Assistant responses identify applied filters/date ranges and state when data is insufficient.
- FR-064 (P1): Export is permission-controlled and audited.

## 7. Non-functional requirements

- NFR-001 Security: Apply least privilege, secure secrets, encryption in transit, and encryption at rest using managed cloud capabilities.
- NFR-002 Tenant isolation: Enforce tenant scope in every data access path, including repositories, background jobs, exports, AI tools, and object storage.
- NFR-003 Reliability: Processing jobs must be durable, retryable, idempotent, and observable.
- NFR-004 Auditability: Material data changes, approvals, overrides, and AI-assisted decisions must be traceable.
- NFR-005 Performance: Establish measurable response-time and throughput targets after baseline workload definition; do not invent SLAs.
- NFR-006 Scalability: Separate web request handling from long-running document processing.
- NFR-007 Maintainability: Enforce module boundaries, automated tests, code formatting, and documented APIs.
- NFR-008 Accessibility: Build accessible forms, tables, status indicators, and keyboard navigation.
- NFR-009 Localization: Store currency, locale, timezone, and jurisdiction explicitly; do not infer from server location.
- NFR-010 Privacy: Minimize document and personal data exposure to LLM providers; define retention and deletion policies before production.
- NFR-011 Observability: Correlate API requests, processing jobs, model calls, and audit events without logging sensitive document contents or secrets.

## 8. Invoice lifecycle (MVP state machine)

Allowed states:
`UPLOADED`, `QUEUED`, `PROCESSING`, `EXTRACTED`, `VALIDATING`, `NEEDS_REVIEW`, `READY_FOR_APPROVAL`, `PENDING_APPROVAL`, `APPROVED`, `REJECTED`, `FAILED`, `CANCELLED`.

Legal transitions and actor permissions:
- `UPLOADED -> QUEUED`: System on upload commit (`FINANCE_OPERATOR`, `ORG_ADMIN`).
- `QUEUED -> PROCESSING`: Worker claims durable job.
- `PROCESSING -> EXTRACTED` or `FAILED`: Worker completes extraction or exhausts retries.
- `EXTRACTED -> VALIDATING`: Worker starts deterministic validation, duplicate check, and PO matching.
- `VALIDATING -> NEEDS_REVIEW` or `READY_FOR_APPROVAL` or `FAILED`: Deterministic engine outcome.
- `NEEDS_REVIEW -> VALIDATING`: `REVIEWER` / `FINANCE_OPERATOR` / `ORG_ADMIN` submits field corrections or exception resolutions (re-runs deterministic validation).
- `READY_FOR_APPROVAL -> PENDING_APPROVAL`: System/operator routes invoice to eligible approvers.
- `PENDING_APPROVAL -> APPROVED` or `REJECTED`: Authorized `APPROVER` / `ORG_ADMIN` (enforcing separation of duties: uploader/reviewer cannot self-approve).
- `FAILED -> QUEUED`: Manual retry by `FINANCE_OPERATOR` / `ORG_ADMIN` with new idempotency attempt.
- `UPLOADED | QUEUED | NEEDS_REVIEW | READY_FOR_APPROVAL | FAILED -> CANCELLED`: `FINANCE_OPERATOR` / `ORG_ADMIN` (never permitted after `APPROVED`).

All transitions are enforced by deterministic domain logic with optimistic locking (`version`). AI agents may never choose or execute state transitions directly.

## 9. AI requirements and constraints

- AI extraction is probabilistic and must be treated as untrusted input.
- Use typed schemas and validate every model response.
- Persist model/provider/model-version metadata, prompt/template version, token usage where available, latency, and outcome.
- Store field-level confidence only if the provider/model produces a meaningful confidence signal; do not fabricate confidence scores.
- Prefer source-grounded answers and evidence references.
- Use allowlisted tools with narrow input/output contracts.
- Apply tenant and user authorization inside each tool implementation.
- Never send data from multiple tenants in one model context.
- Do not use customer data for model training unless explicit contractual/legal approval exists.
- Implement timeouts, bounded retries, rate limits, and fallback-to-review behavior.
- AI output must never directly execute payment, approve invoices, change vendor bank details, or alter access controls.

## 10. Country and tax configuration

The MVP may demonstrate Indian GST scenarios, but must not claim legal/tax compliance without expert validation.

Design for:
- Country and jurisdiction identifiers.
- Tax scheme and tax code.
- Tax registration identifiers.
- Tax component types and rates.
- Effective dates.
- Currency and rounding rules.
- Place-of-supply or equivalent jurisdiction concepts where relevant.
- Configurable required invoice fields.
- Rule version and source/reference metadata.

Tax rules must be versioned and effective-dated. Tax calculations and checks must be deterministic application code, reviewed against authoritative sources. International support is a roadmap capability, not an implied MVP guarantee.

## 11. MVP acceptance criteria

The MVP is demonstrable when:
1. A user can sign in and only access their organization's data.
2. A user can upload a supported invoice file.
3. The document is stored privately and linked to an invoice record.
4. A durable processing job is created and can be retried safely.
5. Extraction returns validated structured data and marks uncertain fields.
6. A user can compare extracted data with the source document.
7. Deterministic validation results are visible and explainable.
8. Potential duplicates are flagged without destructive action.
9. A purchase order can be matched with clear discrepancy details.
10. An authorized approver can approve/reject according to policy.
11. Critical actions are auditable.
12. Dashboard totals are calculated from persisted data and show currency/date context.
13. Automated tests cover critical business and security paths.
14. The application can be deployed to a GCP non-production environment using documented steps.

## 12. Resolved MVP decisions

The following decisions are finalized for the MVP vertical slice (see `docs/architecture/adr/` for architectural details):
- **Authentication model (ADR-003):** Application-issued asymmetric JWT access tokens (15-min) + opaque refresh token rotation in PostgreSQL (`HttpOnly` cookie); managed OIDC/SSO deferred post-MVP.
- **Tenant model (ADR-002):** Shared PostgreSQL database and shared schema with mandatory `organization_id`, composite foreign keys, and PostgreSQL Row-Level Security (RLS) as defense in depth.
- **Model provider & region (ADR-004):** Google Vertex AI (Gemini) in `asia-south1` via Spring AI under enterprise zero-training terms.
- **File limits, languages & retention (ADR-008):** PDF, JPEG, PNG; max 20 MB / 25 pages per PDF; single primary document per invoice; English + Indian GST invoices; 7-year default retention (configurable per org).
- **GST rules:** Versioned, effective-dated Indian GST demonstration rules (CGST/SGST/IGST/CESS) in deterministic code (ADR-009); authoritative review required before claiming statutory compliance.
- **PO matching & credit notes:** Single PO per invoice with partial delivery/invoicing supported via line-item matching and org-configurable tolerances; multi-PO matching and credit notes deferred to P1.
- **Approval matrix:** Single-stage approval with configurable amount thresholds and mandatory separation of duties (uploader/reviewer cannot self-approve).
- **Email ingestion:** Deferred to P1; MVP supports web UI upload and authenticated REST API upload.
- **Performance targets:** No arbitrary SLAs invented upfront; measure baseline throughput/latency during pilot and tune Cloud Run scaling accordingly.
