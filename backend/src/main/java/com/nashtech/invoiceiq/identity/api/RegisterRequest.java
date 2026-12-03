package com.nashtech.invoiceiq.identity.api;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank @Email @Size(max = 320) String email,
        @NotBlank @Size(min = 6, max = 128) String password,
        @NotBlank @Size(max = 255) String displayName,
        @NotBlank @Size(max = 255) String organizationName,
        @NotBlank
        @Pattern(regexp = "^[a-z0-9]+(?:-[a-z0-9]+)*$", message = "slug must be lowercase alphanumeric with hyphens")
        @Size(max = 120) String organizationSlug,
        @Size(min = 2, max = 2) String defaultCountryCode,
        @Size(min = 3, max = 3) String defaultCurrencyCode,
        @Size(max = 64) String businessTimezone
) {
}
