# ADR-001: Modular Monolith and Module Boundaries

- **Status:** Accepted
- **Date:** 2026-11-28
- **Deciders:** InvoiceIQ Product & Engineering

## Context
InvoiceIQ is a multi-tenant Accounts Payable platform with distinct business capabilities (identity, organization, vendor, document, invoice, purchase order, durable processing, extraction, validation, duplicate detection, PO matching, approval, AI assistant, analytics, notification, audit). Starting with distributed microservices would introduce network latency, distributed transaction complexity, operational overhead, and slower iteration for the MVP.

## Decision
Build the backend as a **modular monolith** in Java 25+ / Spring Boot 4+ using explicit module boundaries:
- Modules: `identity`, `organization`, `vendor`, `document`, `invoice`, `purchaseorder`, `processing`, `orchestration`, `extraction`, `validation`, `duplicate`, `matching`, `approval`, `aiassistant`, `analytics`, `notification`, `audit`, and minimal `common`.
- Each module uses internal layering (`api`, `application`, `domain`, `infrastructure`) where `domain` has zero dependencies on Spring MVC, JPA, cloud SDKs, or LLM SDKs.
- Modules communicate through explicit application-level public APIs/ports; cross-module access to internal JPA entities or repositories is prohibited.
- Enforce module boundaries with automated Spring Modulith / ArchUnit verification tests.

## Alternatives Considered
1. **Microservices from day one:** Rejected due to premature operational complexity, distributed data consistency issues, and higher GCP cost.
2. **Unstructured layered monolith:** Rejected because shared entity graphs and cross-module coupling make future extraction and testing difficult.

## Consequences
- **Positive:** Single deployable unit (and optional separate worker deployment from the same codebase), ACID transactions across modules where needed, fast local development, clear ownership.
- **Negative:** Requires discipline and automated boundary tests to prevent accidental coupling.
- **Reversibility:** High; well-defined module ports allow extracting a module (e.g., `extraction` or `processing`) into a standalone service later if scaling demands it.
