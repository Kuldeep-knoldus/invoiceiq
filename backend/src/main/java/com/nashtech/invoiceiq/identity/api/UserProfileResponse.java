package com.nashtech.invoiceiq.identity.api;

import com.nashtech.invoiceiq.common.domain.Role;

import java.util.List;
import java.util.UUID;

public record UserProfileResponse(
        UUID userId,
        String email,
        String displayName,
        UUID activeOrganizationId,
        Role activeRole,
        List<OrganizationMembershipSummary> memberships
) {
    public record OrganizationMembershipSummary(
            UUID organizationId,
            String organizationName,
            String organizationSlug,
            Role role
    ) {
    }
}
