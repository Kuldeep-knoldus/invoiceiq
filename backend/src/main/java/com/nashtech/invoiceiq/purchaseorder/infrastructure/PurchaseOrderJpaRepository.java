package com.nashtech.invoiceiq.purchaseorder.infrastructure;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface PurchaseOrderJpaRepository extends JpaRepository<PurchaseOrderEntity, UUID> {
    boolean existsByOrganizationIdAndPoNumber(UUID organizationId, String poNumber);

    Optional<PurchaseOrderEntity> findByIdAndOrganizationId(UUID id, UUID organizationId);

    Page<PurchaseOrderEntity> findAllByOrganizationId(UUID organizationId, Pageable pageable);
}
