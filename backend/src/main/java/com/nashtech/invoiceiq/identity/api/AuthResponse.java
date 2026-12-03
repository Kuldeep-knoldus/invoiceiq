package com.nashtech.invoiceiq.identity.api;

import com.nashtech.invoiceiq.common.domain.Role;

import java.time.Instant;
import java.util.UUID;

public record AuthResponse(
        String accessToken,
        String tokenType,
        Instant expiresAt,
        UUID userId,
        String email,
        String displayName,
        UUID organizationId,
        String organizationName,
        Role role
) {
}
