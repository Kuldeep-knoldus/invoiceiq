package com.nashtech.invoiceiq.extraction.application;

import com.nashtech.invoiceiq.extraction.domain.ExtractedInvoicePayload;
import com.nashtech.invoiceiq.extraction.domain.ExtractionValidationStatus;

import java.util.List;
import java.util.UUID;

public interface ExtractionFacade {

    ExtractionResult extractAndPersist(ExtractInvoiceCommand command);

    record ExtractInvoiceCommand(
            UUID organizationId,
            UUID invoiceId,
            UUID documentId,
            UUID processingJobId,
            String objectKey,
            String contentType
    ) {
    }

    record ExtractionResult(
            UUID extractionId,
            UUID aiExecutionId,
            ExtractionValidationStatus validationStatus,
            ExtractedInvoicePayload payload,
            List<String> missingOrUncertainFields
    ) {
    }
}
