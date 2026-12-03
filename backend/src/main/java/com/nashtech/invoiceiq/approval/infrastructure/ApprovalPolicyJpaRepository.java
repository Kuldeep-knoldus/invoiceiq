package com.nashtech.invoiceiq.approval.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ApprovalPolicyJpaRepository extends JpaRepository<ApprovalPolicyEntity, UUID> {
    Optional<ApprovalPolicyEntity> findFirstByOrganizationIdAndIsActiveTrueOrderByPolicyVersionDesc(UUID organizationId);
}
