package com.nashtech.invoiceiq.document.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DocumentJpaRepository extends JpaRepository<DocumentEntity, UUID> {
    Optional<DocumentEntity> findByIdAndOrganizationId(UUID id, UUID organizationId);

    List<DocumentEntity> findAllByOrganizationIdAndSha256ChecksumOrderByCreatedAtDesc(
            UUID organizationId,
            String sha256Checksum
    );
}
