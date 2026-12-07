# ADR-003: Authentication and Token Lifecycle

- **Status:** Accepted
- **Date:** 2026-11-28
- **Deciders:** InvoiceIQ Product & Engineering

## Context
InvoiceIQ needs secure authentication, multi-organization membership support, and stateless API authorization without requiring external identity provider setup for initial MVP environments and local development.

## Decision
Use **application-issued asymmetric JWT access tokens paired with opaque refresh token rotation persisted in PostgreSQL**:
1. **Access tokens:** Short-lived (15 minutes) asymmetric RS256/EdDSA-signed JWTs containing `sub` (`user_id`), active `org_id`, `role`, `iss`, `aud`, `iat`, `exp`, and `jti`. Public/private signing keys are managed via Secret Manager (with `kid` header support for key rotation).
2. **Refresh tokens:** Opaque cryptographically random tokens stored as SHA-256 hashes in PostgreSQL (`refresh_token` / session table) with configurable sliding inactivity expiry (default 30 minutes via `JWT_REFRESH_TTL`), single-use rotation, and reuse detection (revoking the token family on replay).
3. **Frontend transport & session lifecycle:** Deliver refresh tokens via `HttpOnly`, `Secure`, `SameSite=Lax` (or `Strict`) cookies; never store refresh tokens or long-lived secrets in `localStorage`. The frontend holds access tokens strictly in memory, coalesces concurrent refresh requests, and enforces a matching 30-minute UI inactivity auto-logout.
4. **Organization switching:** Users belonging to multiple organizations exchange a valid session for a scoped access token bound to the target `organization_id` after verifying active `organization_membership`.
5. **Logout & revocation:** Logout revokes the refresh token family in PostgreSQL immediately.

## Alternatives Considered
1. **Managed OIDC / Identity Provider (Google Identity Platform / Auth0 / Keycloak):** Deferred to post-MVP/enterprise SSO; adds external provisioning and tenant-mapping complexity to initial MVP setup.
2. **Server-side sticky HTTP sessions:** Rejected to keep Cloud Run API instances stateless.

## Consequences
- **Positive:** Self-contained MVP, works identically in local Docker/Testcontainers and Cloud Run, supports multi-org membership cleanly.
- **Negative:** Requires implementing password hashing (Argon2id/BCrypt), brute-force rate limiting, key rotation, and refresh-token rotation securely.
- **Future path:** `user_account` already separates `identity_provider` and `provider_subject`, enabling future OIDC/SAML SSO via a subsequent ADR.
