package com.nashtech.invoiceiq.organization.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface OrganizationJpaRepository extends JpaRepository<OrganizationEntity, UUID> {
    boolean existsBySlug(String slug);
}
