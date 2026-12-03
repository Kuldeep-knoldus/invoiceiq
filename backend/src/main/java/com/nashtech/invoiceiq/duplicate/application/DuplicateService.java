package com.nashtech.invoiceiq.duplicate.application;

import com.nashtech.invoiceiq.duplicate.domain.DuplicatePair;
import com.nashtech.invoiceiq.duplicate.domain.DuplicateReviewStatus;
import com.nashtech.invoiceiq.duplicate.infrastructure.DuplicateCandidateEntity;
import com.nashtech.invoiceiq.duplicate.infrastructure.DuplicateCandidateJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class DuplicateService implements DuplicateFacade {

    private final DuplicateCandidateJpaRepository duplicateRepository;

    @Override
    @Transactional
    public int recordCandidates(UUID organizationId, UUID sourceInvoiceId, List<CandidateMatch> candidates) {
        if (candidates == null || candidates.isEmpty()) {
            return 0;
        }
        int created = 0;
        Instant now = Instant.now();
        for (CandidateMatch match : candidates) {
            if (match.candidateInvoiceId().equals(sourceInvoiceId)) {
                continue;
            }
            DuplicatePair pair = new DuplicatePair(sourceInvoiceId, match.candidateInvoiceId());
            boolean exists = duplicateRepository.existsByOrganizationIdAndInvoiceIdAndCandidateInvoiceId(
                    organizationId,
                    pair.firstInvoiceId(),
                    pair.secondInvoiceId()
            );
            if (!exists) {
                duplicateRepository.save(new DuplicateCandidateEntity(
                        UUID.randomUUID(),
                        organizationId,
                        pair.firstInvoiceId(),
                        pair.secondInvoiceId(),
                        match.detectionMethod(),
                        match.similarityScore(),
                        match.reason(),
                        DuplicateReviewStatus.PENDING_REVIEW,
                        now
                ));
                created++;
            }
        }
        return created;
    }
}
