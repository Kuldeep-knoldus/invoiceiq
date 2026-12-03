package com.nashtech.invoiceiq.approval.infrastructure;

import com.nashtech.invoiceiq.approval.domain.ApprovalTaskStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ApprovalTaskJpaRepository extends JpaRepository<ApprovalTaskEntity, UUID> {
    Optional<ApprovalTaskEntity> findByIdAndOrganizationId(UUID id, UUID organizationId);

    List<ApprovalTaskEntity> findAllByOrganizationIdAndStatus(UUID organizationId, ApprovalTaskStatus status);
}
