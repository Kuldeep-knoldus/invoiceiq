package com.nashtech.invoiceiq.identity.api;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record SwitchOrganizationRequest(
        @NotNull UUID organizationId
) {
}
