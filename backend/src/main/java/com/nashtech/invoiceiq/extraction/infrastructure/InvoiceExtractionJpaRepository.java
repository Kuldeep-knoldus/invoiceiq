package com.nashtech.invoiceiq.extraction.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface InvoiceExtractionJpaRepository extends JpaRepository<InvoiceExtractionEntity, UUID> {
    Optional<InvoiceExtractionEntity> findFirstByOrganizationIdAndInvoiceIdOrderByCreatedAtDesc(
            UUID organizationId,
            UUID invoiceId
    );

    Optional<InvoiceExtractionEntity> findFirstByOrganizationIdAndDocumentIdOrderByCreatedAtDesc(
            UUID organizationId,
            UUID documentId
    );
}
