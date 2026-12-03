package com.nashtech.invoiceiq.organization.api;

import com.nashtech.invoiceiq.organization.application.OrganizationInfo;
import com.nashtech.invoiceiq.organization.application.OrganizationService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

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
}
