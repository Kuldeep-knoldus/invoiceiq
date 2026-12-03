package com.nashtech.invoiceiq.processing.application;

import com.nashtech.invoiceiq.common.application.ResourceNotFoundException;
import com.nashtech.invoiceiq.processing.domain.JobStatus;
import com.nashtech.invoiceiq.processing.domain.JobType;
import com.nashtech.invoiceiq.processing.infrastructure.ProcessingJobEntity;
import com.nashtech.invoiceiq.processing.infrastructure.ProcessingJobJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

@Service
@RequiredArgsConstructor
public class ProcessingJobService implements ProcessingJobFacade {

    private static final int DEFAULT_MAX_ATTEMPTS = 5;

    private final ProcessingJobJpaRepository jobRepository;

    @Override
    @Transactional(readOnly = true)
    public Optional<ProcessingJobInfo> findByOrganizationIdAndIdempotencyKey(UUID organizationId, String idempotencyKey) {
        return jobRepository.findByOrganizationIdAndIdempotencyKey(organizationId, idempotencyKey)
                .map(ProcessingJobService::toInfo);
    }

    @Override
    @Transactional
    public ProcessingJobInfo enqueueJob(UUID organizationId, UUID invoiceId, JobType jobType, String idempotencyKey) {
        ProcessingJobEntity saved = jobRepository.save(new ProcessingJobEntity(
                UUID.randomUUID(),
                organizationId,
                invoiceId,
                jobType,
                idempotencyKey,
                DEFAULT_MAX_ATTEMPTS,
                Instant.now()
        ));
        return toInfo(saved);
    }

    @Override
    @Transactional
    public Optional<ProcessingJobInfo> claimNextJob(String workerId, Duration leaseDuration) {
        return jobRepository.findNextClaimableForUpdate().map(job -> {
            Instant now = Instant.now();
            job.claim(workerId, now, now.plus(leaseDuration));
            return toInfo(jobRepository.save(job));
        });
    }

    @Override
    @Transactional
    public void markCompleted(UUID jobId) {
        ProcessingJobEntity job = jobRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Processing job not found"));
        job.complete(Instant.now());
        jobRepository.save(job);
    }

    @Override
    @Transactional
    public void markFailed(UUID jobId, String errorCode, String errorSummary, boolean retryable) {
        ProcessingJobEntity job = jobRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Processing job not found"));
        Instant now = Instant.now();
        boolean canRetry = retryable && job.getAttemptCount() < job.getMaxAttempts();
        JobStatus nextStatus = canRetry ? JobStatus.RETRY_WAIT : JobStatus.DEAD_LETTER;
        Instant nextAvailable = canRetry ? now.plus(computeBackoffWithJitter(job.getAttemptCount())) : now;
        String truncatedSummary = errorSummary != null && errorSummary.length() > 512
                ? errorSummary.substring(0, 512)
                : errorSummary;
        job.fail(nextStatus, errorCode, truncatedSummary, nextAvailable, now);
        jobRepository.save(job);
    }

    private static Duration computeBackoffWithJitter(int attemptCount) {
        long baseSeconds = (long) Math.min(300, Math.pow(2, Math.max(1, attemptCount)) * 5L);
        long jitterSeconds = ThreadLocalRandom.current().nextLong(0, Math.max(1, baseSeconds / 4));
        return Duration.ofSeconds(baseSeconds + jitterSeconds);
    }

    private static ProcessingJobInfo toInfo(ProcessingJobEntity entity) {
        return new ProcessingJobInfo(
                entity.getId(),
                entity.getOrganizationId(),
                entity.getInvoiceId(),
                entity.getJobType(),
                entity.getStatus(),
                entity.getIdempotencyKey(),
                entity.getAttemptCount(),
                entity.getMaxAttempts(),
                entity.getAvailableAt(),
                entity.getLockedBy(),
                entity.getLeaseExpiresAt(),
                entity.getLastErrorCode(),
                entity.getLastErrorSummary()
        );
    }
}
