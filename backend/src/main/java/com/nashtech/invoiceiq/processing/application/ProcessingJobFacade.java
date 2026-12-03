package com.nashtech.invoiceiq.processing.application;

import com.nashtech.invoiceiq.processing.domain.JobType;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

public interface ProcessingJobFacade {

    Optional<ProcessingJobInfo> findByOrganizationIdAndIdempotencyKey(UUID organizationId, String idempotencyKey);

    ProcessingJobInfo enqueueJob(UUID organizationId, UUID invoiceId, JobType jobType, String idempotencyKey);

    Optional<ProcessingJobInfo> claimNextJob(String workerId, Duration leaseDuration);

    void markCompleted(UUID jobId);

    void markFailed(UUID jobId, String errorCode, String errorSummary, boolean retryable);
}
