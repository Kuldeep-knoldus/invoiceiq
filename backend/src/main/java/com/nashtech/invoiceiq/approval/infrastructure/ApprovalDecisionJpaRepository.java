package com.nashtech.invoiceiq.approval.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ApprovalDecisionJpaRepository extends JpaRepository<ApprovalDecisionEntity, UUID> {
}
