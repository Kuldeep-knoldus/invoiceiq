package com.nashtech.invoiceiq.organization.api;

import jakarta.validation.constraints.NotNull;

import java.util.Map;

public record UpsertOrganizationSettingRequest(
        @NotNull(message = "value must not be null")
        Map<String, Object> value
) {
}
