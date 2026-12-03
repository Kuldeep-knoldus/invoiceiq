# 02 — Technology Stack & Architecture

- Product: InvoiceIQ
- Document type: Technical Architecture Baseline
- Status: Finalized MVP baseline (2026-11-28); exact patch versions pinned in build files

## 1. Architecture principles

1. Start with a modular monolith; do not introduce distributed services without a demonstrated need.
2. Keep domain/business rules independent of web, persistence, cloud, and AI frameworks where practical.
3. Use deterministic code for financial arithmetic, authorization, validation, workflow transitions, and approvals.
4. Treat LLMs and external providers as unreliable infrastructure.
5. Make long-running processing asynchronous, durable, retryable, and idempotent.
6. Enforce tenant isolation at every boundary.
7. Prefer managed GCP services to self-managed infrastructure.
8. Record significant decisions as ADRs.

## 2. Technology baseline

| Layer | Selected technology | Notes |
|---|---|---|
| Frontend | Angular 22+ | Pin exact patch version in `package.json` |
| Backend language | Java 21+ | Toolchain pinned to Java 21 in `backend/build.gradle` |
| Backend framework | Spring Boot 4+ | Pin exact patch version in `build.gradle` |
| AI integration | Gemini REST (`RestClient`) / Spring AI | Behind `ModelGateway`; prompts versioned in `resources/prompts/` |
| Model provider | Google Vertex AI / Gemini (`asia-south1`) | Enterprise data residency & zero-training terms (ADR-004) |
| ORM | Spring Data JPA + Hibernate | Persistence mapping |
| Query layer | QueryDSL (Jakarta) | Use Jakarta-compatible artifacts and annotation processing (ADR-007) |
| Database | PostgreSQL 18+ | Primary transactional store (Cloud SQL for PostgreSQL 18+) |
| Vector search | pgvector | Same PostgreSQL platform where supported; only when needed |
| Security | Spring Security | Authentication and authorization |
| Token format | JWT only if selected by identity design | Validate issuer, audience, expiry, signature, and key rotation |
| Migrations | Liquibase | Schema changes are changeset-driven (`db.changelog-master.yaml`, `base.sql` + incremental changesets) |
| Batch | Spring Batch | Suitable for chunked/restartable batch workloads |
| Object storage | Google Cloud Storage | Private buckets, least-privilege IAM |
| Runtime | Google Cloud Run | Containerized application/worker deployment |
| Database hosting | Cloud SQL for PostgreSQL | Verify extension/version/region support |
| Secrets | Secret Manager | No secrets in source or image |
| Image registry | Artifact Registry | Immutable image tags/digests |
| CI/CD | Cloud Build or approved CI | Build, test, scan, deploy |
| API docs | Springdoc OpenAPI | Publish only as permitted per environment |
| Testing | JUnit 5, Mockito, Testcontainers | Include real PostgreSQL integration tests |
| Build | Gradle | Reproducible builds (`backend/build.gradle`) |
| Static analysis & lint | SpotBugs, `tsc`, Prettier | Enforced via `./gradlew spotbugsMain spotbugsTest` and `npm run lint` |
| Boilerplate reduction | Lombok | Annotation processor ordered before `querydsl-apt` in `build.gradle` |
| Containers | Docker | Multi-stage, non-root runtime image |
| Observability | Cloud Logging/Monitoring; OpenTelemetry where useful | Correlation IDs and trace propagation |

Exact versions are intentionally not hardcoded in this document. The engineering team must verify compatibility and pin versions in `build.gradle`, Angular package manifests, and container base images. Do not combine framework major versions based on assumptions.

## 3. High-level system context

```text
                 Browser
                   |
              Angular SPA
                   |
             HTTPS / API
                   |
             Cloud Run API
                   |
       +-----------+-----------+
       |           |           |
   Cloud SQL   Cloud Storage  Vertex AI
  PostgreSQL    (documents)   (LLM)
       |
  Durable processing
  records / outbox
       |
  Worker deployment
  (Cloud Run worker/job)
       |
  Extraction / validation /
  duplicate / PO matching
       |
  Approval workflow
```

The API and worker may initially be deployed from the same codebase as separate Cloud Run services or jobs, with separate service accounts and scaling settings. Avoid making a synchronous HTTP request wait for a full document/LLM workflow.

## 4. Backend modular monolith

Suggested top-level modules:

- `identity`: authentication integration and user identity.
- `organization`: tenant lifecycle, organization settings, membership.
- `vendor`: vendor master data and tax identifiers.
- `document`: upload metadata, file validation, object storage adapter.
- `invoice`: invoice aggregate, line items, tax components, lifecycle.
- `purchaseorder`: purchase orders and line items.
- `processing`: durable job records, leases, retries, idempotency.
- `orchestration`: background worker coordination across `processing`, `invoice`, `extraction`, `validation`, and `duplicate` (keeps `invoice` and `processing` acyclic).
- `extraction`: model-backed document extraction and schema validation.
- `validation`: deterministic invoice and tax rule execution.
- `duplicate`: exact and similarity-assisted duplicate detection.
- `matching`: invoice-to-PO matching and tolerances.
- `approval`: approval policies, tasks, decisions, separation of duties.
- `aiassistant`: authorized financial Q&A tools and retrieval.
- `analytics`: tenant-scoped reporting queries.
- `notification`: email/in-app notifications.
- `audit`: append-oriented audit records.
- `common`: only genuinely cross-cutting primitives; avoid turning it into a dumping ground.

Each module should expose a deliberate public API. Other modules must not reach into its internal repositories or persistence entities. Use Spring Modulith verification/tests where appropriate.

## 5. Layering and dependency direction

Recommended module internals:

```text
module/
  api/              # inbound REST controllers and request/response DTOs
  application/      # use cases, commands, queries, orchestration
  domain/           # business concepts, policies, state transitions
  infrastructure/   # JPA, cloud adapters, model adapters, external clients
```

Dependency direction:
- API depends on application interfaces/use cases.
- Application coordinates domain and ports.
- Domain must not depend on Spring MVC, JPA, cloud SDKs, or LLM SDKs.
- Infrastructure implements application/domain-facing ports.
- Do not expose JPA entities as API contracts.

For a small module, avoid creating empty packages purely to satisfy a template. Keep boundaries meaningful.

## 6. Invoice processing architecture

### Durable flow
1. API validates upload and writes file to private Cloud Storage.
2. API creates document/invoice metadata and a durable processing request in PostgreSQL.
3. The transaction commits.
4. A worker claims pending work using a concurrency-safe mechanism.
5. Worker processes the document using an idempotency key.
6. Extraction result and provenance are persisted.
7. Deterministic validation, duplicate detection, and PO matching execute.
8. The workflow state is updated with a version/optimistic-lock check.
9. Exceptions are routed to human review.
10. All material actions are auditable.

### Reliability
- Do not use in-memory Spring events as the sole durable queue.
- Prefer a database-backed job table or transactional outbox for MVP.
- Use bounded retries with exponential backoff and jitter for transient failures.
- Classify permanent failures separately from transient failures.
- Make each stage idempotent using job/stage keys and unique constraints.
- Use leases/claim timeouts so abandoned jobs can be recovered.
- Define a dead-letter/manual recovery state in the database.
- Avoid holding database transactions open during LLM or cloud network calls.
- Persist stage transitions before/after external calls with enough data to resume safely.

Spring Batch is appropriate for restartable, chunk-oriented batch workloads. A lightweight job/outbox worker may be simpler for per-invoice orchestration. Choose based on actual workload; do not force every asynchronous task into Spring Batch.

## 7. AI integration architecture

Use Spring AI behind an application-owned interface/port so business modules are not coupled to a particular model provider.

Responsibilities:
- `InvoiceExtractionService`: request extraction using a versioned schema/prompt.
- `ModelGateway`: provider configuration, timeouts, retry policy, usage metadata.
- `ToolRegistry`: exposes narrow, allowlisted tools.
- `AgentOrchestrator`: coordinates bounded tasks and validates results.
- `PromptCatalog`: versioned prompts stored and reviewed as code/configuration.
- `AiExecutionRepository`: stores execution metadata and outcomes.
- `AiEvaluation`: regression dataset and evaluation tests.

Use structured output where supported, but still validate output with application schemas and domain rules. Tool calling is not authorization: every tool must independently authenticate/authorize and enforce tenant scope.

Do not assume that a framework's agent abstraction automatically provides durable orchestration, exactly-once execution, or secure authorization. Those guarantees must be implemented and tested by the application.

## 8. QueryDSL and persistence

- Use Spring Data JPA for standard persistence operations.
- Use QueryDSL for complex dynamic filtering, projections, and reporting queries where it improves type safety/readability.
- Keep query construction in repository/query adapter classes.
- Do not use QueryDSL to bypass tenant scoping.
- Avoid fetching large object graphs; use projections and pagination.
- Add indexes based on actual query patterns and query plans.
- Use optimistic locking for concurrently updated workflow aggregates where appropriate.
- Use `BigDecimal` for monetary values and explicit currency metadata.
- Store timestamps in UTC; retain business timezone where needed.
- Use Liquibase changelogs (`base.sql` + incremental changesets) as the schema source of truth.
- Never rely on Hibernate auto-DDL in shared or production environments.

## 9. Multi-tenancy

MVP proposal: shared PostgreSQL database with a mandatory `organization_id`/tenant discriminator on tenant-owned records.

Mandatory controls:
- Resolve tenant from trusted authenticated principal/context.
- Do not trust tenant ID from request body/query parameters as authorization.
- Scope every repository query, update, delete, export, and background job by tenant.
- Include tenant identity in durable job records and verify it before processing.
- Use tenant-specific object storage paths and authorization checks.
- Include tenant context in audit records and observability metadata.
- Add negative tests proving cross-tenant reads/writes are rejected.
- Consider PostgreSQL row-level security only as defense in depth, with connection-pool/session-context behavior carefully tested.

A move to schema-per-tenant or database-per-tenant requires an ADR and migration plan.

## 10. Security architecture

- Use Spring Security with explicit authorization policies.
- Prefer a reputable identity provider for production if available; document issuer, audience, token lifecycle, refresh, logout, and key rotation.
- If issuing JWTs, use asymmetric signing where appropriate and secure key management.
- Enforce object-level authorization, not only endpoint role checks.
- Validate uploads and protect against malicious files, decompression bombs, oversized PDFs, and parser vulnerabilities.
- Keep Cloud Storage buckets private; use short-lived signed URLs only after authorization.
- Use Secret Manager and workload identity/service accounts; avoid service-account key files where possible.
- Redact sensitive data from logs, traces, prompts, and error messages.
- Define retention, deletion, backup, and restore procedures.
- Perform dependency and container vulnerability scanning.

## 11. GCP deployment view

Proposed services:
- Cloud Run: stateless API and worker services.
- Cloud SQL for PostgreSQL: transactional data; verify required PostgreSQL and pgvector support in target region.
- Cloud Storage: invoice originals and derived artifacts.
- Vertex AI: model access, subject to region, data governance, and provider review.
- Secret Manager: secrets and configuration references.
- Artifact Registry: container images.
- Cloud Build: CI/CD where selected.
- Cloud Logging and Cloud Monitoring: logs, metrics, alerts.
- Cloud Tasks: optional durable task delivery if/when database-backed worker polling is insufficient.
- Pub/Sub: optional future event distribution; not required for MVP.

Use separate projects/environments for development, staging, and production where practical. Apply least-privilege service accounts and budget alerts.

## 12. API conventions

- REST over HTTPS with versioned base path, e.g. `/api/v1`.
- Use consistent request/response DTOs and error format.
- Validate input at boundaries.
- Use pagination for collection endpoints.
- Use idempotency keys for retryable commands such as upload initiation or processing requests where applicable.
- Return an operation/job identifier for asynchronous work.
- Do not expose internal stack traces or provider error payloads.
- Document authorization requirements and error cases in OpenAPI.

## 13. Architecture decision records

Accepted MVP ADRs in `docs/architecture/adr/`:
- [ADR-001: Modular monolith and module boundaries](architecture/adr/ADR-001-modular-monolith-and-boundaries.md)
- [ADR-002: Tenant isolation model](architecture/adr/ADR-002-tenant-isolation-model.md)
- [ADR-003: Authentication and token lifecycle](architecture/adr/ADR-003-authentication-and-token-lifecycle.md)
- [ADR-004: Model provider and data residency](architecture/adr/ADR-004-model-provider-and-data-residency.md)
- [ADR-005: Durable background processing mechanism](architecture/adr/ADR-005-durable-background-processing.md)
- [ADR-006: GCP environment and deployment topology](architecture/adr/ADR-006-gcp-deployment-topology.md)
- [ADR-007: QueryDSL artifact and Jakarta compatibility](architecture/adr/ADR-007-querydsl-jakarta-compatibility.md)
- [ADR-008: Document retention and privacy](architecture/adr/ADR-008-document-retention-and-privacy.md)
- [ADR-009: Tax rules configuration/versioning](architecture/adr/ADR-009-tax-rules-configuration-and-versioning.md)

Each ADR records context, decision, alternatives, consequences, status (`Accepted`), and date.
