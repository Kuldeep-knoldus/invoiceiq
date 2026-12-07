# ADR-004: Model Provider and Data Residency

- **Status:** Accepted
- **Date:** 2026-11-28
- **Deciders:** InvoiceIQ Product & Engineering

## Context
InvoiceIQ uses LLMs for structured invoice data extraction and an assistive financial Q&A experience. Invoices contain sensitive financial and PII data, and India-oriented MVP deployments require clear data residency and zero-training guarantees.

## Decision
Use **Google Vertex AI (Gemini)** accessed through **Spring AI** behind an application-owned `ModelGateway` / `InvoiceExtractionService` port:
1. **Provider & Region:** Google Vertex AI Gemini models deployed in `asia-south1` (Mumbai) as the primary GCP region (with configurable region/endpoint per environment).
2. **Data governance:** Vertex AI enterprise terms ensure customer prompts and documents are not used to train foundation models.
3. **Abstraction:** Business modules depend only on internal ports (`InvoiceExtractionService`, `ModelGateway`), never directly on Vertex AI SDK classes.
4. **Structured output & validation:** Use schema-constrained structured output, but treat all model output as untrusted input-validating against application schemas and deterministic rules before persistence.
5. **Observability & privacy:** Persist model provider, model name, prompt version, token usage, latency, and outcome in `ai_execution`; redact secrets and avoid logging raw document contents.

## Alternatives Considered
1. **Gemini Developer API (API key):** Rejected for production/staging due to weaker enterprise IAM/VPC/data-residency controls compared to Vertex AI workload identity.
2. **Third-party external LLM APIs:** Rejected to keep data within the GCP project boundary and avoid extra vendor DPA/key management overhead.

## Consequences
- **Positive:** Native GCP IAM workload identity (no static API keys in Cloud Run), regional data residency (`asia-south1`), enterprise zero-training guarantees.
- **Negative:** Requires verifying Gemini model availability in `asia-south1` and configuring fallback/timeout handling for provider rate limits.
