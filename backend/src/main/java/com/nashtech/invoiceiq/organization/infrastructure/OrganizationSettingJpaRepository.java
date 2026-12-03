package com.nashtech.invoiceiq.organization.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OrganizationSettingJpaRepository extends JpaRepository<OrganizationSettingEntity, UUID> {

    List<OrganizationSettingEntity> findAllByOrganizationIdOrderBySettingKeyAsc(UUID organizationId);

    Optional<OrganizationSettingEntity> findByOrganizationIdAndSettingKey(UUID organizationId, String settingKey);
}
