# ADR-002: Tenant Isolation Model

- **Status:** Accepted
- **Date:** 2026-11-28
- **Deciders:** InvoiceIQ Product & Engineering

## Context
InvoiceIQ is a multi-tenant B2B SaaS platform handling sensitive financial documents. A cross-tenant data leak is a critical security and compliance failure. We must choose a tenancy isolation model for PostgreSQL and Cloud Storage that balances strong isolation with MVP operational simplicity.

## Decision
Use a **shared PostgreSQL database and shared schema** with mandatory `organization_id UUID NOT NULL` on all tenant-owned tables, reinforced by **PostgreSQL Row-Level Security (RLS)** as defense in depth:
1. **Trusted context:** `organization_id` and `user_id` are derived exclusively from the verified server-side authentication principal/session context—never from request bodies or query parameters alone.
2. **Composite foreign keys:** Tenant-owned parent-child relationships use composite foreign keys `(organization_id, <parent_id>)` to prevent cross-tenant references at the database level.
3. **PostgreSQL RLS:** Enable RLS policies on tenant-owned tables using a transaction-scoped session setting (e.g., `SET LOCAL app.current_organization_id = '...'`), thoroughly tested with HikariCP connection pooling to ensure no session-state leakage across requests.
4. **Object storage:** Cloud Storage keys are prefixed by tenant (`orgs/{organization_id}/invoices/...`) and accessed only after backend authorization.
5. **Negative testing:** Integration tests must prove Tenant A cannot read, update, delete, or trigger jobs on Tenant B resources.

## Alternatives Considered
1. **Shared DB without RLS (application-only scoping):** Rejected as weaker defense in depth; a single missed predicate in a native/QueryDSL query could leak data.
2. **Schema-per-tenant or Database-per-tenant:** Rejected for MVP due to Liquibase changelog fan-out complexity, connection-pool exhaustion, and operational overhead.

## Consequences
- **Positive:** Simple schema migrations, efficient connection pooling, strong database-level backstop via composite FKs + RLS.
- **Negative:** Every transaction must reliably set `app.current_organization_id` (and background workers must set it per claimed job); requires dedicated connection-pool tests.
- **Future path:** Moving high-compliance enterprise tenants to dedicated schemas/databases later requires a new ADR and migration plan.
