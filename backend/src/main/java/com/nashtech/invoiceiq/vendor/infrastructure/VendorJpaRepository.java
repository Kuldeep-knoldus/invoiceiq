package com.nashtech.invoiceiq.vendor.infrastructure;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface VendorJpaRepository extends JpaRepository<VendorEntity, UUID> {

    boolean existsByOrganizationIdAndVendorCode(UUID organizationId, String vendorCode);

    Optional<VendorEntity> findByIdAndOrganizationId(UUID id, UUID organizationId);

    Page<VendorEntity> findAllByOrganizationId(UUID organizationId, Pageable pageable);
}
