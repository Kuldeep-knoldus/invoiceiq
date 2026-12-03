package com.nashtech.invoiceiq.organization.application;

public record CreateOrganizationCommand(
        String name,
        String slug,
        String defaultCountryCode,
        String defaultCurrencyCode,
        String businessTimezone
) {
}
