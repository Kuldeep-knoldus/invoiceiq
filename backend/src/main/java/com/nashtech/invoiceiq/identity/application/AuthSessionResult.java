package com.nashtech.invoiceiq.identity.application;

import com.nashtech.invoiceiq.common.domain.Role;

import java.time.Instant;
import java.util.UUID;

public record AuthSessionResult(
        String accessToken,
        Instant accessTokenExpiresAt,
        String refreshToken,
        UUID userId,
        String email,
        String displayName,
        UUID organizationId,
        String organizationName,
        Role role
) {
}
