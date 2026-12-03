package com.nashtech.invoiceiq.vendor.application;

import java.util.UUID;

public interface VendorFacade {
    VendorInfo requireActiveVendor(UUID organizationId, UUID vendorId);
}
