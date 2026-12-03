# ADR-006: GCP Environment and Deployment Topology

- **Status:** Accepted
- **Date:** 2026-11-28
- **Deciders:** InvoiceIQ Product & Engineering

## Context
InvoiceIQ targets Google Cloud Platform with managed services, separate web/worker scaling, and reproducible builds without managing Kubernetes or self-hosted databases.

## Decision
Deploy InvoiceIQ on **GCP managed serverless and data services** across isolated `dev`, `staging`, and `prod` GCP projects (region `asia-south1`):
- **Compute:** Two Cloud Run services built from the same Gradle/Docker codebase:
  - `invoiceiq-api`: stateless HTTPS REST API + Angular SPA static/CDN or Cloud Run serving.
  - `invoiceiq-worker`: background processing service (or Cloud Run job/worker) with dedicated least-privilege service account.
- **Database:** Cloud SQL for PostgreSQL **18+** (with `pgvector` extension enabled only when retrieval use cases are active), private IP / Cloud SQL Auth Proxy, automated backups.
- **Storage:** Private Google Cloud Storage buckets with uniform bucket-level access and short-lived signed URLs.
- **Security & CI/CD:** Secret Manager for signing keys/secrets, Workload Identity (no JSON key files), Artifact Registry for immutable container images, Cloud Build for CI/CD, Cloud Logging & Monitoring with budget alerts.
- **Runtime baseline:** Java **25+**, Spring Boot **4+**, Spring AI (compatible with Spring Boot 4+), Angular **22+** (exact patch versions pinned in `build.gradle` and `package.json`).

## Alternatives Considered
1. **GKE (Kubernetes):** Rejected as excessive operational overhead for MVP.
2. **Single combined Cloud Run service for API + background worker:** Rejected because Cloud Run throttles CPU outside active HTTP requests unless configured for always-on CPU, and separating services allows independent scaling and IAM isolation.

## Consequences
- **Positive:** Pay-per-use scaling, zero OS/cluster patching, clear IAM separation between API and worker.
- **Negative:** Requires configuring Cloud SQL connector/VPC access and ensuring worker Cloud Run service uses min-instances or CPU-always-allocated if polling continuously.
