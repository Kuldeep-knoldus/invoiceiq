package com.nashtech.invoiceiq.common.application;

import com.nashtech.invoiceiq.common.domain.AuthenticatedPrincipal;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Resolves the trusted tenant and user context from the server-side security context
 * or an explicit scoped override (for background workers and integration tests).
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class TenantContext {

    private static final ThreadLocal<UUID> OVERRIDE_ORGANIZATION_ID = new ThreadLocal<>();

    public static Optional<AuthenticatedPrincipal> currentPrincipal() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.isAuthenticated()
                && authentication.getPrincipal() instanceof AuthenticatedPrincipal principal) {
            return Optional.of(principal);
        }
        return Optional.empty();
    }

    public static AuthenticatedPrincipal requirePrincipal() {
        return currentPrincipal()
                .orElseThrow(() -> new UnauthorizedException("Authentication is required"));
    }

    public static Optional<UUID> currentOrganizationId() {
        UUID override = OVERRIDE_ORGANIZATION_ID.get();
        if (override != null) {
            return Optional.of(override);
        }
        return currentPrincipal().map(AuthenticatedPrincipal::organizationId);
    }

    public static UUID requireOrganizationId() {
        return currentOrganizationId()
                .orElseThrow(() -> new UnauthorizedException("Organization context is required"));
    }

    public static <T> T runWithOrganization(UUID organizationId, Supplier<T> action) {
        UUID previous = OVERRIDE_ORGANIZATION_ID.get();
        OVERRIDE_ORGANIZATION_ID.set(organizationId);
        try {
            return action.get();
        } finally {
            if (previous != null) {
                OVERRIDE_ORGANIZATION_ID.set(previous);
            } else {
                OVERRIDE_ORGANIZATION_ID.remove();
            }
        }
    }
}
