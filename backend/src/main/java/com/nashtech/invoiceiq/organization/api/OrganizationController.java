package com.nashtech.invoiceiq.organization.api;

import com.nashtech.invoiceiq.organization.application.OrganizationInfo;
import com.nashtech.invoiceiq.organization.application.OrganizationService;
import com.nashtech.invoiceiq.organization.application.OrganizationSettingView;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Validated
@RestController
@RequestMapping("/api/v1/organizations/current")
public class OrganizationController {

    private final OrganizationService organizationService;

    public OrganizationController(OrganizationService organizationService) {
        this.organizationService = organizationService;
    }

    @GetMapping
    public OrganizationInfo getCurrentOrganization() {
        return organizationService.getCurrentOrganization();
    }

    @GetMapping("/settings")
    public List<OrganizationSettingView> getCurrentSettings() {
        return organizationService.getCurrentSettings();
    }

    @PutMapping("/settings/{settingKey}")
    @PreAuthorize("hasRole('ADMIN')")
    public OrganizationSettingView upsertSetting(
            @PathVariable @NotBlank @Size(max = 128) String settingKey,
            @Valid @RequestBody UpsertOrganizationSettingRequest request
    ) {
        return organizationService.upsertSetting(settingKey, request.value());
    }
}
