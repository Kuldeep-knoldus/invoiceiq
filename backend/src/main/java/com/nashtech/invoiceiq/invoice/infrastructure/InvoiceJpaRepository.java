package com.nashtech.invoiceiq.invoice.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface InvoiceJpaRepository extends JpaRepository<InvoiceEntity, UUID> {
    Optional<InvoiceEntity> findByIdAndOrganizationId(UUID id, UUID organizationId);

    List<InvoiceEntity> findAllByOrganizationIdAndIdNotAndVendorIdAndNormalizedInvoiceNumber(
            UUID organizationId,
            UUID excludeId,
            UUID vendorId,
            String normalizedInvoiceNumber
    );

    List<InvoiceEntity> findAllByOrganizationIdAndIdNotAndNormalizedInvoiceNumberAndTotalAmount(
            UUID organizationId,
            UUID excludeId,
            String normalizedInvoiceNumber,
            BigDecimal totalAmount
    );
}
