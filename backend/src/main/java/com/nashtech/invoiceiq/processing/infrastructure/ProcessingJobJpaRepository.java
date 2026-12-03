package com.nashtech.invoiceiq.processing.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;
import java.util.UUID;

public interface ProcessingJobJpaRepository extends JpaRepository<ProcessingJobEntity, UUID> {

    Optional<ProcessingJobEntity> findByOrganizationIdAndIdempotencyKey(UUID organizationId, String idempotencyKey);

    @Query(value = """
            SELECT * FROM processing_job
            WHERE (status IN ('QUEUED', 'RETRY_WAIT') AND available_at <= NOW())
               OR (status = 'CLAIMED' AND lease_expires_at < NOW())
            ORDER BY available_at ASC
            LIMIT 1
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    Optional<ProcessingJobEntity> findNextClaimableForUpdate();
}
