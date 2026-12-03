package com.nashtech.invoiceiq.duplicate.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface DuplicateCandidateJpaRepository extends JpaRepository<DuplicateCandidateEntity, UUID> {

    boolean existsByOrganizationIdAndInvoiceIdAndCandidateInvoiceId(
            UUID organizationId,
            UUID invoiceId,
            UUID candidateInvoiceId
    );

    List<DuplicateCandidateEntity> findAllByOrganizationId(UUID organizationId);
}
