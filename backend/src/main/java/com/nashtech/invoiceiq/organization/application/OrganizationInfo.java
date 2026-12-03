package com.nashtech.invoiceiq.organization.application;

import com.nashtech.invoiceiq.organization.domain.OrganizationStatus;

import java.util.UUID;

public record OrganizationInfo(
        UUID id,
        String name,
        String slug,
        String defaultCountryCode,
        String defaultCurrencyCode,
        String businessTimezone,
        OrganizationStatus status
) {
}
