package com.nashtech.invoiceiq.vendor.api;

import com.nashtech.invoiceiq.common.api.PageResponse;
import com.nashtech.invoiceiq.vendor.application.CreateVendorCommand;
import com.nashtech.invoiceiq.vendor.application.VendorInfo;
import com.nashtech.invoiceiq.vendor.application.VendorService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/vendors")
public class VendorController {

    private final VendorService vendorService;

    public VendorController(VendorService vendorService) {
        this.vendorService = vendorService;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<VendorInfo> createVendor(@Valid @RequestBody CreateVendorRequest request) {
        VendorInfo created = vendorService.createVendor(new CreateVendorCommand(
                request.vendorCode(),
                request.legalName(),
                request.displayName(),
                request.countryCode(),
                request.defaultCurrencyCode()
        ));
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping
    public PageResponse<VendorInfo> listVendors(@PageableDefault(size = 20, sort = "legalName") Pageable pageable) {
        return PageResponse.from(vendorService.listVendors(pageable));
    }

    @GetMapping("/{vendorId}")
    public VendorInfo getVendor(@PathVariable UUID vendorId) {
        return vendorService.getVendor(vendorId);
    }
}
