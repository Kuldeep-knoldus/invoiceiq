package com.nashtech.invoiceiq.invoice.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface InvoiceLineItemJpaRepository extends JpaRepository<InvoiceLineItemEntity, UUID> {
    void deleteAllByOrganizationIdAndInvoiceId(UUID organizationId, UUID invoiceId);

    List<InvoiceLineItemEntity> findAllByOrganizationIdAndInvoiceIdOrderByLineNumberAsc(
            UUID organizationId,
            UUID invoiceId
    );
}
