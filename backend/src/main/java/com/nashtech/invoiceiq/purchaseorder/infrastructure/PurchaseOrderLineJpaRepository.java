package com.nashtech.invoiceiq.purchaseorder.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface PurchaseOrderLineJpaRepository extends JpaRepository<PurchaseOrderLineEntity, UUID> {
    List<PurchaseOrderLineEntity> findAllByOrganizationIdAndPurchaseOrderIdOrderByLineNumberAsc(
            UUID organizationId,
            UUID purchaseOrderId
    );
}
