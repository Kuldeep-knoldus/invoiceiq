package com.nashtech.invoiceiq.identity.api;

import com.nashtech.invoiceiq.identity.application.OrganizationManagementService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/organizations")
@RequiredArgsConstructor
public class OrganizationManagementController {

    private final OrganizationManagementService organizationManagementService;

    @GetMapping
    public List<OrganizationManagementService.ManagedOrganizationView> listMyOrganizations() {
        return organizationManagementService.listMyOrganizations();
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<OrganizationManagementService.ManagedOrganizationView> createOrganization(
            @Valid @RequestBody CreateOrgRequest request
    ) {
        OrganizationManagementService.ManagedOrganizationView created = organizationManagementService.createOrganization(
                request.name(),
                request.slug(),
                request.defaultCountryCode(),
                request.defaultCurrencyCode(),
                request.businessTimezone()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{organizationId}")
    @PreAuthorize("hasRole('ADMIN')")
    public OrganizationManagementService.ManagedOrganizationView updateOrganization(
            @PathVariable UUID organizationId,
            @Valid @RequestBody UpdateOrgRequest request
    ) {
        return organizationManagementService.updateOrganization(
                organizationId,
                request.name(),
                request.defaultCountryCode(),
                request.defaultCurrencyCode(),
                request.businessTimezone()
        );
    }

    @DeleteMapping("/{organizationId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deleteOrganization(@PathVariable UUID organizationId) {
        organizationManagementService.deleteOrganization(organizationId);
        return ResponseEntity.noContent().build();
    }

    public record CreateOrgRequest(
            @NotBlank @Size(max = 255) String name,
            @NotBlank @Size(min = 2, max = 120) @Pattern(regexp = "^[a-z0-9-]+$") String slug,
            @Size(min = 2, max = 2) String defaultCountryCode,
            @Size(min = 3, max = 3) String defaultCurrencyCode,
            @Size(max = 64) String businessTimezone
    ) {
    }

    public record UpdateOrgRequest(
            @NotBlank @Size(max = 255) String name,
            @Size(min = 2, max = 2) String defaultCountryCode,
            @Size(min = 3, max = 3) String defaultCurrencyCode,
            @Size(max = 64) String businessTimezone
    ) {
    }
}
