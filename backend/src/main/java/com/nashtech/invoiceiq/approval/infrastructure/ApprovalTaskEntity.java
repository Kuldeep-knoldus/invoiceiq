package com.nashtech.invoiceiq.approval.infrastructure;

import com.nashtech.invoiceiq.approval.domain.ApprovalTaskStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "approval_task")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ApprovalTaskEntity {

    @Id
    private UUID id;

    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Column(name = "approval_request_id", nullable = false)
    private UUID approvalRequestId;

    @Column(name = "assignee_user_id")
    private UUID assigneeUserId;

    @Column(name = "assignee_role_code", length = 64)
    private String assigneeRoleCode;

    @Column(name = "step_number", nullable = false)
    private int stepNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private ApprovalTaskStatus status;

    @Column(name = "due_at")
    private Instant dueAt;

    @Version
    @Column(nullable = false)
    private int version;

    public ApprovalTaskEntity(
            UUID id,
            UUID organizationId,
            UUID approvalRequestId,
            UUID assigneeUserId,
            String assigneeRoleCode,
            int stepNumber
    ) {
        this.id = id;
        this.organizationId = organizationId;
        this.approvalRequestId = approvalRequestId;
        this.assigneeUserId = assigneeUserId;
        this.assigneeRoleCode = assigneeRoleCode;
        this.stepNumber = stepNumber;
        this.status = ApprovalTaskStatus.PENDING;
    }

    public void markCompleted() {
        this.status = ApprovalTaskStatus.COMPLETED;
    }
}
