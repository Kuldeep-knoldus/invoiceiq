# 03 — Development Standards & Rules

- Product: InvoiceIQ
- Document type: Engineering Development Standard
- Status: Mandatory baseline for contributors and AI coding agents

## 1. General rules

1. Read `AGENTS.md` and relevant product/architecture documents before making changes.
2. Prefer simple, maintainable solutions over clever abstractions.
3. Do not introduce a dependency or infrastructure component without a concrete need.
4. Do not mix unrelated refactoring with feature work.
5. Do not silently change public API contracts, database semantics, security behavior, or workflow states.
6. Keep business rules explicit, testable, and independent of UI/LLM behavior.
7. All code must compile, pass relevant tests, and be formatted before a change is considered complete.
8. Never commit secrets, customer documents, production data, or credentials.

## 2. Frontend — Angular

### Project standards
- Use the exact Angular version pinned in the repository.
- Use standalone components and modern Angular APIs.
- Use strict TypeScript settings; avoid `any`. If unavoidable, isolate and explain it.
- Prefer feature-oriented organization aligned with business modules.
- Lazy-load feature routes.
- Keep components focused on presentation and interaction; move business orchestration into services/facades where appropriate.
- Use Angular signals for local/reactive UI state where suitable; use RxJS for streams, async composition, and event-driven flows.
- Do not duplicate server-side business rules in the browser. UI validation improves usability but backend validation is authoritative.

### Components and state
- Prefer small, reusable components with clear inputs/outputs.
- Use `OnPush`-compatible patterns and avoid unnecessary subscriptions.
- Clean up subscriptions; prefer `async` pipe or lifecycle-aware interop.
- Do not subscribe inside subscribe.
- Keep server state distinct from transient UI state.
- Avoid global state libraries unless complexity justifies them and an ADR/decision is recorded.

### Forms and API
- Use typed reactive forms.
- Keep Angular form validators, required field indicators (`*`), input constraints (`maxlength`, `min`, `pattern`), and TypeScript API models strictly in sync with backend request DTO Bean Validation annotations (`@NotBlank`, `@NotNull`, `@Size`, `@Min`/`@DecimalMin`, `@Email`, `@Pattern`) and response schemas.
- Show field-level validation and accessible error messages using the shared `FieldErrorComponent` (`<app-field-error>`).
- Centralize API communication and error normalization.
- Use functional interceptors/guards where appropriate.
- Do not store sensitive tokens in browser local storage by default. Follow the approved authentication architecture.
- Never trust client-side role checks for security.

### UI quality
- Support keyboard navigation, semantic HTML, labels, focus states, and accessible status indicators.
- Use consistent loading, empty, error, and retry states.
- Format money using explicit currency/locale metadata; never assume INR.
- Display timezone and date context clearly.
- Do not show a green success state for unverified AI output.

### Frontend testing
- Test component behavior, forms, route protection, API error states, and critical user journeys.
- Mock network boundaries; do not mock the behavior under test.
- Include tests for unauthorized and cross-tenant UI states, while recognizing backend enforcement is mandatory.

## 3. Backend — Java 21+ and Spring Boot 4+

### Java standards
- Use Java 21+ language features where they improve clarity.
- Use meaningful names and small methods.
- Prefer immutable value objects/records for suitable DTOs and value types.
- Use `Optional` for return semantics where appropriate; do not use it indiscriminately for fields or parameters.
- Use `BigDecimal` for all monetary arithmetic.
- Avoid static mutable state.
- Handle exceptions deliberately; do not swallow exceptions or return fake success values.

### Spring standards
- Use constructor injection (Lombok `@RequiredArgsConstructor` is permitted on services/controllers); do not use field injection.
- Keep controllers thin.
- Put use-case orchestration in application services.
- Keep domain rules in domain services/entities/value objects as appropriate.
- Use `@Transactional` at clear application-service boundaries.
- Keep external network calls (LLM, storage) outside long-running database transactions.
- Use configuration properties with validation rather than scattered `@Value` strings.
- Avoid circular dependencies and service-to-service call chains that obscure ownership.
- Do not expose JPA entities directly from controllers.

### API standards
- Use request and response DTOs.
- Validate requests with Jakarta Bean Validation.
- Whenever a request/response DTO, validation constraint, or endpoint path changes on the backend, update the corresponding Angular TypeScript models, typed reactive form validators, and UI field constraints in the same change so backend and frontend contracts never drift.
- Use consistent HTTP status codes and a consistent error schema.
- Use global exception handling (`ProblemDetail` or the agreed API error contract).
- Add pagination, sorting allowlists, and bounded page sizes.
- Version APIs deliberately.
- Never return stack traces, SQL, secrets, or raw provider errors.

### Persistence and QueryDSL
- Use Spring Data JPA for standard CRUD and repository operations.
- Use QueryDSL for complex dynamic filters, projections, and joins where it adds value.
- Keep QueryDSL predicates in focused query repository classes.
- Always include tenant scope in tenant-owned queries.
- Use explicit fetch plans/projections to avoid N+1 queries.
- Do not expose generated Q-types outside persistence/query infrastructure.
- Use optimistic locking where concurrent updates can conflict.
- Avoid cascade settings that can accidentally delete financial records.
- Prefer soft deletion only where legally/business appropriate; document retention semantics.

### Transactions and concurrency
- Define transaction boundaries around business operations.
- Do not hold transactions open while waiting for an LLM or cloud storage.
- Use unique constraints and idempotency records to prevent duplicate processing.
- Use locking/version checks for approval and invoice state transitions.
- Handle retryable database conflicts deliberately.
- Ensure an approval action cannot be applied twice.

## 4. Database and migration standards

- PostgreSQL is the source of truth for transactional data.
- Liquibase migrations (`base.sql` + incremental changesets) are mandatory for schema changes; never edit an already-applied changeset.
- Never use automatic schema mutation in shared environments.
- Migrations must be forward-safe and reviewed.
- Avoid destructive migrations without a staged migration/rollback plan.
- Use explicit precision/scale for monetary columns.
- Store currency code separately from amount.
- Use UTC timestamps; retain business timezone when relevant.
- Add indexes based on measured access patterns and query plans.
- Add foreign keys and unique constraints for critical invariants.
- Ensure tenant identifiers are included in relevant unique constraints.
- Do not store arbitrary unvalidated LLM JSON as trusted business data.
- Store model raw responses only if justified, access-controlled, redacted where needed, and covered by retention policy.

## 5. Security and privacy standards

- Enforce authentication and authorization on the server.
- Derive tenant context from trusted identity context.
- Test tenant isolation for every new tenant-owned resource.
- Apply least privilege to application users, service accounts, and cloud resources.
- Validate and sanitize uploaded files; use private object storage.
- Protect against IDOR, injection, SSRF, CSRF where applicable, XSS, and insecure direct file access.
- Do not log passwords, tokens, API keys, full invoice content, bank details, or unnecessary personal data.
- Use Secret Manager in deployed environments.
- Encrypt traffic with TLS.
- Define retention and deletion behavior for source files, extracted data, logs, and backups.
- Do not use real customer data in development/test environments unless explicitly approved and protected.

## 6. AI and financial correctness

- LLM responses are untrusted input.
- Validate all structured outputs before persistence or use.
- Use deterministic code for arithmetic, tax calculation, currency rounding, authorization, approval, and workflow state transitions.
- Never allow an AI tool to approve an invoice, initiate payment, modify vendor bank details, change roles, or bypass controls.
- Every AI tool must have a narrow contract, explicit authorization, tenant scope, validation, timeout, and audit/trace metadata.
- Provide human review for uncertain extraction and material discrepancies.
- Record prompt/schema/model versions for reproducibility.
- Do not claim model confidence unless the model/provider supplies a meaningful signal.
- Use an evaluation dataset for extraction and assistant regression testing.

## 7. Background processing

- Critical jobs must be durably represented in PostgreSQL or an approved durable task system.
- In-memory Spring events may notify components but cannot be the only record of critical work.
- Jobs must be idempotent and retryable.
- Use bounded retries, backoff, and jitter.
- Distinguish transient and permanent failures.
- Record attempts, last error category, timestamps, and next eligible retry time.
- Avoid duplicate job claims with safe locking/lease semantics.
- Do not hold DB transactions open during external AI/model calls.
- Do not add Kafka or Redis without an approved ADR.

## 8. Testing standards

### Backend
- Unit tests for domain rules, state transitions, validation, and matching.
- MVC/API tests for request validation, status codes, and authorization.
- Repository tests against PostgreSQL using Testcontainers.
- Integration tests for Liquibase changelogs.
- Tests for idempotency, retries, concurrency, and tenant isolation.
- Contract tests for external provider adapters where useful.

### Frontend
- Component and service tests.
- Form validation tests.
- Route/authorization behavior tests.
- Critical workflow tests.
- Accessibility checks for important screens.

### AI
- Fixed evaluation examples for extraction.
- Schema validation tests for malformed model output.
- Tests for missing/ambiguous fields.
- Prompt injection and malicious document-content tests.
- Tool authorization and tenant-isolation tests.
- Timeout, rate-limit, and provider-failure tests.
- Regression comparisons when prompt/model configuration changes.

### Test quality
- Tests must be deterministic where possible.
- Do not call paid live model APIs in ordinary unit tests.
- Use recorded fixtures or controlled fakes for routine CI; run a separate opt-in evaluation suite against live models.
- Never weaken assertions just to make a failing test pass.

## 9. Code quality and Git

- Use the agreed formatter and static analysis configuration.
- Keep methods/classes cohesive.
- Avoid commented-out code and unexplained TODOs.
- Add comments for rationale, not obvious syntax.
- Use descriptive commit messages.
- Keep pull requests focused and explain behavior, risk, migration, and tests.
- Require review for security, tenant isolation, tax rules, approval workflow, and schema changes.
- Update OpenAPI and docs when contracts change.

## 10. Definition of Done

A change is done only when:
- Acceptance criteria are met.
- Code follows module boundaries and conventions.
- Relevant automated tests pass.
- Build and static checks pass.
- Database migrations are included and tested if needed.
- Authorization and tenant isolation are verified.
- Logs/metrics/audit behavior is appropriate.
- API/UI documentation is updated, and backend DTOs/validation constraints remain in sync with frontend models and forms.
- No secrets or sensitive test data are introduced.
- Known limitations are reported.
