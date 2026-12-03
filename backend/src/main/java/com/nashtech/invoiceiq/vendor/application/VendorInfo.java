package com.nashtech.invoiceiq.vendor.application;

import com.nashtech.invoiceiq.vendor.domain.VendorStatus;

import java.util.UUID;

public record VendorInfo(
        UUID id,
        UUID organizationId,
        String vendorCode,
        String legalName,
        String displayName,
        String countryCode,
        String defaultCurrencyCode,
        VendorStatus status
) {
}
