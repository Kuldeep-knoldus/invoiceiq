package com.nashtech.invoiceiq.matching.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface InvoicePoMatchLineJpaRepository extends JpaRepository<InvoicePoMatchLineEntity, UUID> {
}
