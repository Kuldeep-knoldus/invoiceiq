package com.nashtech.invoiceiq.duplicate.application;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public interface DuplicateFacade {

    int recordCandidates(UUID organizationId, UUID sourceInvoiceId, List<CandidateMatch> candidates);

    record CandidateMatch(
            UUID candidateInvoiceId,
            String detectionMethod,
            BigDecimal similarityScore,
            Map<String, Object> reason
    ) {
    }
}
