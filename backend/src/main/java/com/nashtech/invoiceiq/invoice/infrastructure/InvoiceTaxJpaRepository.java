package com.nashtech.invoiceiq.invoice.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface InvoiceTaxJpaRepository extends JpaRepository<InvoiceTaxEntity, UUID> {
    void deleteAllByOrganizationIdAndInvoiceId(UUID organizationId, UUID invoiceId);
}
