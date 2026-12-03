# ADR-005: Durable Background Processing Mechanism

- **Status:** Accepted
- **Date:** 2026-11-28
- **Deciders:** InvoiceIQ Product & Engineering

## Context
Invoice ingestion involves slow, failure-prone operations (document parsing, Vertex AI extraction, deterministic validation, duplicate detection, PO matching). Synchronous HTTP requests must not block on LLM calls, and in-memory Spring events are not durable across Cloud Run restarts.

## Decision
Use a **PostgreSQL-backed durable job / transactional outbox table** with a **Cloud Run worker** polling with concurrency-safe leases:
1. **Transactional enqueue:** When an invoice is uploaded, the API writes `document`, `invoice`, and `processing_job` in the same ACID PostgreSQL transaction.
2. **Concurrency-safe claiming:** Workers claim pending jobs using `SELECT ... FOR UPDATE SKIP LOCKED` with a `lease_expires_at` timestamp and `worker_id`.
3. **Idempotency & retries:** Each job carries an idempotency key and stage state. Transient failures retry with exponential backoff + jitter up to `max_attempts`; permanent or exhausted failures transition to a dead-letter/manual recovery state (`FAILED` / `DEAD_LETTER`).
4. **Transaction boundaries:** Workers release DB transactions before calling Cloud Storage or Vertex AI, then open a short transaction to persist results and advance stage state with optimistic locking (`version`).
5. **No Kafka/Redis:** Explicitly excluded from MVP per architectural constraints.

## Alternatives Considered
1. **PostgreSQL outbox + Google Cloud Tasks:** Deferred as an optional scale-up path; adds Cloud Tasks queue provisioning and OIDC push-auth configuration not needed for MVP volumes.
2. **Kafka / Redis queues:** Rejected per MVP technology constraints.

## Consequences
- **Positive:** Zero extra messaging infrastructure, guaranteed atomicity between invoice creation and job creation, easy local testing with Testcontainers.
- **Negative:** Polling introduces slight latency (e.g., 1–5s) and requires tuning poll intervals and Cloud Run min-instances/scaling. Can be upgraded to Cloud Tasks later without changing domain logic.
