package com.nashtech.invoiceiq.identity.application;

import com.nashtech.invoiceiq.common.domain.Role;

import java.time.Instant;
import java.util.UUID;

public interface TokenService {

    IssuedAccessToken issueAccessToken(UUID userId, UUID organizationId, String email, Role role);

    record IssuedAccessToken(String token, Instant expiresAt) {
    }
}
