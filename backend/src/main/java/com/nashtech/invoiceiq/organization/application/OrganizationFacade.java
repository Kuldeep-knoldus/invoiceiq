package com.nashtech.invoiceiq.organization.application;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/**
 * Public application API of the organization module.
 */
public interface OrganizationFacade {

    OrganizationInfo createOrganization(CreateOrganizationCommand command);

    OrganizationInfo requireActiveOrganization(UUID organizationId);

    Map<UUID, OrganizationInfo> findAllByIds(Collection<UUID> organizationIds);

    OrganizationInfo updateOrganization(
            UUID organizationId,
            String name,
            String defaultCountryCode,
            String defaultCurrencyCode,
            String businessTimezone
    );

    void archiveOrganization(UUID organizationId);
}
