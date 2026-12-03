package com.nashtech.invoiceiq.vendor.application;

public record CreateVendorCommand(
        String vendorCode,
        String legalName,
        String displayName,
        String countryCode,
        String defaultCurrencyCode
) {
}
