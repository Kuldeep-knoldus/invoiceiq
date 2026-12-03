package com.nashtech.invoiceiq.extraction.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface AiExecutionJpaRepository extends JpaRepository<AiExecutionEntity, UUID> {
    Optional<AiExecutionEntity> findFirstByOrganizationIdAndInvoiceIdOrderByStartedAtDesc(
            UUID organizationId,
            UUID invoiceId
    );
}
