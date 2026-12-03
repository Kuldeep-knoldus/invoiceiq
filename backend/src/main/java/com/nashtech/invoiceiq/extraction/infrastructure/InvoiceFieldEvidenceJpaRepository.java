package com.nashtech.invoiceiq.extraction.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface InvoiceFieldEvidenceJpaRepository extends JpaRepository<InvoiceFieldEvidenceEntity, UUID> {
}
