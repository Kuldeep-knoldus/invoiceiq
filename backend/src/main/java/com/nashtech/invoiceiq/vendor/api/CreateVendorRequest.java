package com.nashtech.invoiceiq.vendor.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateVendorRequest(
        @Size(max = 64) String vendorCode,
        @NotBlank @Size(max = 255) String legalName,
        @Size(max = 255) String displayName,
        @Size(min = 2, max = 2) String countryCode,
        @Size(min = 3, max = 3) String defaultCurrencyCode
) {
}
