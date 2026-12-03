# ADR-007: QueryDSL Artifact and Jakarta Compatibility

- **Status:** Accepted
- **Date:** 2026-11-28
- **Deciders:** InvoiceIQ Product & Engineering

## Context
InvoiceIQ uses Spring Boot 4+ (`jakarta.persistence.*`) and requires QueryDSL for dynamic invoice filtering, PO matching queries, and reporting projections. Legacy `com.querydsl` artifacts default to `javax.persistence` unless configured with the `:jakarta` classifier or a Jakarta-native fork, which causes annotation processing and compile failures.

## Decision
Use **Jakarta-compatible QueryDSL artifacts** (`com.querydsl:querydsl-jpa` with `<classifier>jakarta</classifier>` and `com.querydsl:querydsl-apt` with `<classifier>jakarta</classifier>`, or the maintained OpenFeign QueryDSL Jakarta release, pinned in `pom.xml`):
1. Configure Maven annotation processing (`maven-compiler-plugin` / `apt-maven-plugin`) to generate `Q*` classes strictly within persistence/query packages.
2. Keep QueryDSL predicates and `JPAQueryFactory` usage encapsulated inside `*QueryRepository` adapters in `infrastructure/`.
3. Never expose generated `Q*` types to `domain/`, `application/`, or `api/` layers.
4. Every QueryDSL query on tenant-owned tables must accept and apply `organizationId` from trusted context.

## Alternatives Considered
1. **JPA Criteria API only:** Rejected because complex multi-join reporting projections become verbose and error-prone.
2. **Raw native SQL everywhere:** Rejected for routine dynamic filters due to loss of compile-time type safety.

## Consequences
- **Positive:** Type-safe dynamic queries and DTO projections compatible with Spring Boot 4+ / Hibernate.
- **Negative:** Requires careful `pom.xml` annotation processor alignment when upgrading Spring Boot / Hibernate versions.
