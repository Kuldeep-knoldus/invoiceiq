# InvoiceIQ

Multi-tenant, AI-assisted Accounts Payable platform.

## Local Development Setup

### 1. Environment Variables

Set the Gemini API key in your shell or IDE run configuration before starting the backend (never commit real API keys to source control):

```powershell
# PowerShell
$env:GEMINI_API_KEY="your-gemini-api-key"
```

```bash
# Bash / macOS / Linux
export GEMINI_API_KEY="your-gemini-api-key"
```

Key backend environment variables (configured in [application.yaml](backend/src/main/resources/application.yaml)):

| Variable | Default | Description |
|---|---|---|
| `GEMINI_API_KEY` | *(empty)* | Google Gemini API key (if empty, extraction/assistant falls back to safe review/deterministic summary) |
| `AI_PROVIDER` | `gemini` | Model provider (`gemini` or `stub`) |
| `AI_MODEL` | `gemini-2.5-flash` | Gemini model name |
| `DB_URL` | `jdbc:postgresql://localhost:5432/invoiceiq` | PostgreSQL JDBC URL |
| `DB_USERNAME` | `invoiceiq` | PostgreSQL username |
| `DB_PASSWORD` | `invoiceiq_dev_password` | PostgreSQL password |

### 2. Start PostgreSQL

```bash
docker compose up -d
```

### 3. Run Backend & Frontend

```bash
# Backend (Java 21+, Gradle)
cd backend
./gradlew bootRun
./gradlew spotbugsMain spotbugsTest test

# Frontend (Angular 22+)
cd frontend
npm install
npm start
npm run lint
npm test
npm run build
```

---

## Project Documentation

This repository contains the finalized MVP baseline documentation and Architecture Decision Records (ADRs) for InvoiceIQ:

1. [AGENTS.md](AGENTS.md) - entry point and mandatory rules for AI coding agents.
2. [docs/01-product-requirements.md](docs/01-product-requirements.md) - product vision, scope, requirements, workflows, state machine, and acceptance criteria.
3. [docs/02-tech-stack-architecture.md](docs/02-tech-stack-architecture.md) - technology baseline, modular monolith, GCP architecture, processing, and security design.
4. [docs/03-development-rules.md](docs/03-development-rules.md) - frontend/backend/database/security/testing standards.
5. [docs/04-ai-agent-guidelines.md](docs/04-ai-agent-guidelines.md) - coding assistant rules and runtime AI governance.
6. [docs/05-database-design-er-diagram.md](docs/05-database-design-er-diagram.md) - logical data model, PostgreSQL 18+ design, and Liquibase changelog plan.
7. `docs/architecture/adr/` - accepted Architecture Decision Records (`ADR-001` through `ADR-009`, indexed in [docs/02-tech-stack-architecture.md](docs/02-tech-stack-architecture.md#13-architecture-decision-records)).

MVP architectural and product decisions are finalized in the documents and ADRs above. Any future changes to scope, stack, or schema should be recorded via a new or updated ADR.
