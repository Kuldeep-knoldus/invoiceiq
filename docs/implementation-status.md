# InvoiceIQ - Implementation Status

- **Status as of:** 2026-12-07
- **Runtime Environment:** Java 21 LTS (Corretto 21.0.5), Spring Boot 4.2.0, Angular 22.3.0, PostgreSQL 18+ (Cloud SQL / Docker)
- **Modular Monolith Verification:** Spring Modulith verification (`ModularArchitectureTests` and `package-info.java`) removed per user instruction (note: conflicts with ADR-001 automated boundary test requirement)

---

## 1. Backend Modules & Capabilities

| Module | Public Contract / Facade | Core Entities / Repositories | Test Coverage | Status | Notes |
|---|---|---|---|---|---|
| `identity` | `OrganizationMembershipEntity`, `UserAccountEntity`, `RefreshTokenEntity` | `OrganizationMembershipJpaRepository`, `UserAccountJpaRepository`, `RefreshTokenJpaRepository` | Integration test in `AuthAndTenantIsolationIntegrationTests` | ✅ Completed | JWT asymmetric tokens (15m), 30m sliding refresh token rotation, replay detection, tenant switching, frontend 30m idle logout |
| `organization` | `OrganizationFacade` | `OrganizationEntity`, `OrganizationSettingEntity` | Integration test in `AuthAndTenantIsolationIntegrationTests` | ✅ Completed | Tenant configuration, RLS enforcement defense-in-depth, localized settings |
| `vendor` | `VendorFacade` | `VendorEntity` | `VendorJpaRepository`, `VendorDocumentInvoiceProcessingIntegrationTests` | ✅ Completed | Vendor master data, ISO country/currency validation, tenant scoping |
| `document` | `DocumentFacade` | Storage adapter (`LocalFileObjectStorageAdapter`), `DocumentMetadataEntity` | `DocumentValidationServiceTests` | ✅ Completed | MIME/signature validation, 20MB limit, private bucket/local storage |
| `invoice` | `InvoiceFacade` | `InvoiceEntity`, `InvoiceLineItemEntity`, `InvoiceTaxEntity`, `InvoiceFieldCorrectionEntity` | `InvoiceStateMachineTests`, `VendorDocumentInvoiceProcessingIntegrationTests` | ✅ Completed | 12-state state machine, idempotency key replay, field corrections, QueryDSL dynamic search |
| `purchaseorder` | `PurchaseOrderFacade` | `PurchaseOrderEntity`, `PurchaseOrderLineEntity` | `PoMatchingAndApprovalIntegrationTests` | ✅ Completed | PO creation, tolerance configuration, line item associations |
| `extraction` | `ModelGateway` | `InvoiceExtractionEntity`, `ExtractedInvoicePayload` | `GeminiModelGatewayTests`, `InvoiceProcessingPipelineIntegrationTests` | ✅ Completed | Gemini Vertex AI adapter with structured schemas, retry & timeout handling, test stubs |
| `validation` | `ValidationFacade` | `ValidationRunEntity`, `ValidationFindingEntity`, `TaxRuleEntity` | `ValidationRuleEngineTests` | ✅ Completed | Deterministic Indian GST engine (CGST/SGST/IGST/CESS), arithmetic invariants |
| `duplicate` | `DuplicateDetectionFacade` | `DuplicateCandidateEntity` | `ExtractedInvoiceAndDuplicateUnitTests` | ✅ Completed | Non-destructive exact key & fuzzy similarity detection, candidate pair persistence |
| `matching` | `PoMatchingFacade` | `PoMatchEntity`, `PoMatchLineEntity` | `PoMatchingEngineTests` | ✅ Completed | Header & line-level matching, tolerance bounds, explainable match statuses |
| `approval` | `ApprovalService` | `ApprovalPolicyEntity`, `ApprovalRequestEntity`, `ApprovalTaskEntity`, `ApprovalDecisionEntity` | `PoMatchingAndApprovalIntegrationTests` | ✅ Completed | Single-stage policies, role-based tasks, mandatory separation of duties (uploader cannot approve) |
| `analytics` | `AnalyticsService` | Status aggregates & dashboard projections | `AnalyticsAssistantNotificationAndCorrectionIntegrationTests` | ✅ Completed | Database-persisted metrics by status, currency, and date range |
| `aiassistant` | `AiAssistantService` | Allowlisted read-only tools, Gemini Q&A with intent-aware deterministic fallback | `AiAssistantServiceTests`, `AnalyticsAssistantNotificationAndCorrectionIntegrationTests` | ✅ Completed | Strictly tenant-scoped, status-filtered answers, natural-language date-range extraction |
| `notification`| `NotificationService` | `NotificationEntity` | `AnalyticsAssistantNotificationAndCorrectionIntegrationTests` | ✅ Completed | User- & tenant-isolated in-app notification inbox |
| `audit` | `AuditFacade` | `AuditEventEntity` | Checked across all integration tests | ✅ Completed | Append-only audit events with JSON before/after snapshots and correlation IDs |
| `orchestration`| `InvoiceProcessingWorker` | Durable job lease claim, stage transitions | `InvoiceProcessingPipelineIntegrationTests` | ✅ Completed | Acyclic worker polling, retry backoff with jitter, dead-letter routing |

---

## 2. Frontend Modules & Screens

| Feature Route | Component | Mockup Reference | Status | Notes |
|---|---|---|---|---|
| `/auth/login` | `LoginComponent` | `sign_in_tenant_entry` | ✅ Completed | Email/password, organization slug, token refresh management |
| `/dashboard` | `DashboardComponent` | `operational_dashboard_invoice_register` | ✅ Completed | KPI summary cards, date range filter, status filtering, invoice register table |
| `/invoices/:id` | `InvoiceDetailComponent` | `evidence_linked_invoice_review_po_match` | ✅ Completed | Header summary, PO matching action, AI extraction viewer, human review field correction |
| `/approvals` | `ApprovalsComponent` | `approval_queue_decision` | ✅ Completed | Pending task queue, separation-of-duties enforcement, approve/reject modal |
| `/vendors` | `VendorsComponent` | `vendor_directory_org_settings` | ✅ Completed | Vendor master listing, modal for supplier registration |
| `/purchase-orders` | `PurchaseOrdersComponent` | `purchase_orders_tolerance_settings` | ✅ Completed | PO register, line item expansion, creation form with tolerances |
| `/assistant` | `AssistantComponent` | `financial_q_a_assistant_reports` | ✅ Completed | Voice-enabled IQ AI Agent (Web Speech STT/TTS, animated robot avatar, SVG Donut/Bar chart, expandable chat) |
| `/notifications` | `NotificationsComponent` | Mockup suite | ✅ Completed | In-app alerts, read tracking |
| `/users` | `UsersComponent` | `platform_admin_tenant_lifecycle_roles` | ✅ Completed | Member listing, role assignment (ADMIN, MANAGER, USER) |
| `/settings` | `OrganizationSettingsComponent` | `vendor_directory_org_settings` | ✅ Completed | Organization details and key-value tolerance configuration |

---

## 3. Database & Migrations

- **Liquibase changelog:** `db.changelog-master.yaml`
- **Baseline:** `base.sql`
- **Changesets:**
  - `001-force-rls.sql`: Row-Level Security baseline on all tenant-scoped tables
  - `002-vendor-document-invoice-processing-audit.sql`: Vendor, document, invoice, processing, audit tables
  - `003-extraction-validation-duplicate.sql`: Extraction entities, validation findings, duplicate pairs
  - `004-po-matching-approval.sql`: PO, matching, approval policies, requests, tasks, decisions
  - `005-notification-and-field-correction.sql`: Notification and field correction audit tables
  - `006-simplify-roles.sql`: Role constraint simplification (`ADMIN`, `MANAGER`, `USER`)

---

## 4. Test Suite Baseline

- **Architecture tests:** Removed (`ModularArchitectureTests` removed along with `package-info.java`)
- **Unit tests:** Backend unit suites passing (`DocumentValidationServiceTests`, `ExtractedInvoiceAndDuplicateUnitTests`, `InvoiceStateMachineTests`, `PoMatchingEngineTests`, `ValidationRuleEngineTests`, `GeminiModelGatewayTests`, `AiAssistantServiceTests`); Frontend Vitest suite passing (11 files, 19 tests).
- **Integration tests:** 5 test suites defined with MockMvc & Testcontainers PostgreSQL (requires Docker daemon in environment).
