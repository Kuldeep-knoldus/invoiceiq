package com.nashtech.invoiceiq.processing.application;

import com.nashtech.invoiceiq.processing.domain.JobStatus;
import com.nashtech.invoiceiq.processing.domain.JobType;

import java.time.Instant;
import java.util.UUID;

public record ProcessingJobInfo(
        UUID id,
        UUID organizationId,
        UUID invoiceId,
        JobType jobType,
        JobStatus status,
        String idempotencyKey,
        int attemptCount,
        int maxAttempts,
        Instant availableAt,
        String lockedBy,
        Instant leaseExpiresAt,
        String lastErrorCode,
        String lastErrorSummary
) {
}
