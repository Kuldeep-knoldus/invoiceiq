# InvoiceIQ - AI Agent Entry Point

## Purpose
InvoiceIQ is a multi-tenant, AI-assisted Accounts Payable platform. It helps finance teams ingest invoices, extract structured data, validate invoice details, detect potential duplicates, match invoices to purchase orders, route exceptions for human review, and report on payable operations.

This file is the mandatory entry point for AI coding agents and contributors.

## Mandatory reading order
Before changing code, read:
1. [docs/01-product-requirements.md](docs/01-product-requirements.md)
2. [docs/02-tech-stack-architecture.md](docs/02-tech-stack-architecture.md)
3. [docs/03-development-rules.md](docs/03-development-rules.md)
4. [docs/04-ai-agent-guidelines.md](docs/04-ai-agent-guidelines.md)
5. [docs/05-database-design-er-diagram.md](docs/05-database-design-er-diagram.md)
6. Accepted Architecture Decision Records under `docs/architecture/adr/` (indexed in [docs/02-tech-stack-architecture.md](docs/02-tech-stack-architecture.md#13-architecture-decision-records)).
7. Any relevant module-specific documentation under `docs/`.

If a requested change conflicts with these documents, do not silently choose an interpretation. Explain the conflict and ask for clarification, unless the correct resolution is unambiguously specified by an accepted Architecture Decision Record (ADR).

## Product boundaries
- Build an invoice-processing and Accounts Payable workflow product, not a general-purpose ERP.
- The initial release is an MVP with Indian GST-oriented examples and an extensible design for other countries and tax regimes.
- Country-specific tax behavior must be configurable and reviewed against authoritative requirements before being represented as compliant.
- AI may extract, classify, summarize, recommend, and invoke explicitly authorized tools.
- Deterministic application code owns arithmetic, validation rules, authorization, state transitions, duplicate constraints, and approval enforcement.
- AI must never autonomously approve or pay an invoice in the MVP.

## Technology constraints
- Frontend: Angular 22+ (use the project-pinned version).
- Backend: Java 21+ and Spring Boot 4+ (use the project-pinned compatible version in `backend/build.gradle`).
- AI integration: `ModelGateway` (`GeminiModelGateway` via `RestClient` + versioned prompts in `backend/src/main/resources/prompts/`, or Spring AI); initial provider decision must be recorded in configuration/ADR.
- Persistence: PostgreSQL, Spring Data JPA/Hibernate, QueryDSL for complex dynamic queries.
- Vector search: PostgreSQL with pgvector only where a real retrieval use case exists.
- Security: Spring Security; token/session design must be documented and implemented securely.
- Migrations: Liquibase (`db.changelog-master.yaml` with `base.sql` baseline + incremental changesets).
- Cloud: Google Cloud Platform. Preferred services: Cloud Run, Cloud SQL for PostgreSQL, Cloud Storage, Secret Manager, Artifact Registry, Cloud Build, Cloud Logging and Cloud Monitoring.
- Build: Gradle; containerization: Docker.
- No Kafka or Redis in the initial MVP. Do not add them without a documented requirement and an approved ADR.
- Background processing must be durable and retryable. Do not rely on in-memory Spring application events as the only record or delivery mechanism for critical work.

## Required engineering behavior
- Inspect existing code and tests before editing.
- Follow the existing module boundaries and conventions.
- Make the smallest coherent change that satisfies the requirement.
- Do not create duplicate services, DTOs, utilities, or abstractions.
- Do not introduce dependencies, infrastructure, or patterns without explaining why they are needed.
- Never hardcode secrets, tenant identifiers, tax rates, currency assumptions, or environment-specific values.
- Never weaken authentication, authorization, tenant isolation, validation, auditability, or approval controls to make a demo work.
- Do not fabricate test results, cloud deployment status, model capabilities, or compliance claims.

## Required completion report
For each implementation task, report:
1. What changed and why.
2. Files/modules changed.
3. API/database contract changes, if any.
4. Tests added or updated and their actual results.
5. Security, tenant-isolation, and data-migration considerations.
6. Known limitations, assumptions, and follow-up work.

A task is not complete merely because code was generated. It is complete when the relevant checks pass and the behavior is documented.
