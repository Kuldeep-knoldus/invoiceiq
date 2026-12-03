package com.nashtech.invoiceiq.processing.infrastructure;

import com.nashtech.invoiceiq.processing.domain.JobStatus;
import com.nashtech.invoiceiq.processing.domain.JobType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "processing_job")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProcessingJobEntity {

    @Id
    private UUID id;

    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Column(name = "invoice_id", nullable = false)
    private UUID invoiceId;

    @Enumerated(EnumType.STRING)
    @Column(name = "job_type", nullable = false, length = 64)
    private JobType jobType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private JobStatus status;

    @Column(name = "idempotency_key", nullable = false, length = 128)
    private String idempotencyKey;

    @Column(name = "attempt_count", nullable = false)
    private int attemptCount;

    @Column(name = "max_attempts", nullable = false)
    private int maxAttempts;

    @Column(name = "available_at", nullable = false)
    private Instant availableAt;

    @Column(name = "locked_at")
    private Instant lockedAt;

    @Column(name = "locked_by", length = 128)
    private String lockedBy;

    @Column(name = "lease_expires_at")
    private Instant leaseExpiresAt;

    @Column(name = "last_error_code", length = 64)
    private String lastErrorCode;

    @Column(name = "last_error_summary", length = 512)
    private String lastErrorSummary;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public ProcessingJobEntity(
            UUID id,
            UUID organizationId,
            UUID invoiceId,
            JobType jobType,
            String idempotencyKey,
            int maxAttempts,
            Instant now
    ) {
        this.id = id;
        this.organizationId = organizationId;
        this.invoiceId = invoiceId;
        this.jobType = jobType;
        this.status = JobStatus.QUEUED;
        this.idempotencyKey = idempotencyKey;
        this.attemptCount = 0;
        this.maxAttempts = maxAttempts;
        this.availableAt = now;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void claim(String workerId, Instant now, Instant leaseExpiresAt) {
        this.status = JobStatus.CLAIMED;
        this.attemptCount += 1;
        this.lockedAt = now;
        this.lockedBy = workerId;
        this.leaseExpiresAt = leaseExpiresAt;
        this.updatedAt = now;
    }

    public void complete(Instant now) {
        this.status = JobStatus.COMPLETED;
        this.lockedAt = null;
        this.lockedBy = null;
        this.leaseExpiresAt = null;
        this.updatedAt = now;
    }

    public void fail(JobStatus nextStatus, String errorCode, String errorSummary, Instant nextAvailableAt, Instant now) {
        this.status = nextStatus;
        this.lastErrorCode = errorCode;
        this.lastErrorSummary = errorSummary;
        this.availableAt = nextAvailableAt;
        this.lockedAt = null;
        this.lockedBy = null;
        this.leaseExpiresAt = null;
        this.updatedAt = now;
    }
}
