package com.nashtech.invoiceiq.common.domain;

import java.security.Principal;
import java.util.Objects;
import java.util.UUID;

/**
 * Trusted server-side authenticated principal derived from a verified JWT.
 */
public record AuthenticatedPrincipal(
        UUID userId,
        UUID organizationId,
        String email,
        Role role
) implements Principal {

    public AuthenticatedPrincipal {
        Objects.requireNonNull(userId, "userId must not be null");
        Objects.requireNonNull(organizationId, "organizationId must not be null");
        Objects.requireNonNull(email, "email must not be null");
        Objects.requireNonNull(role, "role must not be null");
    }

    @Override
    public String getName() {
        return userId.toString();
    }
}
