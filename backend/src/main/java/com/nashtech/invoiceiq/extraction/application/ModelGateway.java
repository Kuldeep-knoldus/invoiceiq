package com.nashtech.invoiceiq.extraction.application;

import com.nashtech.invoiceiq.extraction.domain.ExtractedInvoicePayload;

import java.util.UUID;

public interface ModelGateway {

    ModelExtractionResponse extractInvoice(ModelExtractionRequest request);

    record ModelExtractionRequest(
            UUID organizationId,
            UUID invoiceId,
            UUID documentId,
            String contentType,
            byte[] documentBytes,
            String promptVersion,
            String schemaVersion
    ) {
    }

    record ModelExtractionResponse(
            String provider,
            String modelName,
            ExtractedInvoicePayload payload,
            Integer inputTokens,
            Integer outputTokens,
            String errorCategory
    ) {
        public ModelExtractionResponse(
                String provider,
                String modelName,
                ExtractedInvoicePayload payload,
                Integer inputTokens,
                Integer outputTokens
        ) {
            this(provider, modelName, payload, inputTokens, outputTokens, null);
        }
    }
}
