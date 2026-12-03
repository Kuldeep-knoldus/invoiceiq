package com.nashtech.invoiceiq.approval.infrastructure;

import com.nashtech.invoiceiq.approval.domain.ApprovalRequestStatus;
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
@Table(name = "approval_request")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ApprovalRequestEntity {

    @Id
    private UUID id;

    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Column(name = "invoice_id", nullable = false)
    private UUID invoiceId;

    @Column(name = "policy_id", nullable = false)
    private UUID policyId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private ApprovalRequestStatus status;

    @Column(name = "current_step", nullable = false)
    private int currentStep;

    @Column(name = "submitted_by", nullable = false)
    private UUID submittedBy;

    @Column(name = "submitted_at", nullable = false)
    private Instant submittedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Version
    @Column(nullable = false)
    private int version;

    public ApprovalRequestEntity(
            UUID id,
            UUID organizationId,
            UUID invoiceId,
            UUID policyId,
            UUID submittedBy,
            Instant submittedAt
    ) {
        this.id = id;
        this.organizationId = organizationId;
        this.invoiceId = invoiceId;
        this.policyId = policyId;
        this.status = ApprovalRequestStatus.PENDING;
        this.currentStep = 1;
        this.submittedBy = submittedBy;
        this.submittedAt = submittedAt;
    }

    public void complete(ApprovalRequestStatus finalStatus, Instant completedAt) {
        this.status = finalStatus;
        this.completedAt = completedAt;
    }
}
