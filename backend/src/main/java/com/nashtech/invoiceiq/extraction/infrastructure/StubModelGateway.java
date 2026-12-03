package com.nashtech.invoiceiq.extraction.infrastructure;

import com.nashtech.invoiceiq.extraction.application.ModelGateway;
import com.nashtech.invoiceiq.extraction.domain.ExtractedInvoicePayload;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Local/CI fallback ModelGateway when an external/local LLM provider is not enabled.
 * Explicitly marks all required fields as uncertain so invoices route to human review
 * without fabricating extracted values.
 */
@Component
@ConditionalOnProperty(name = "invoiceiq.ai.provider", havingValue = "stub", matchIfMissing = true)
public class StubModelGateway implements ModelGateway {

    @Override
    public ModelExtractionResponse extractInvoice(ModelExtractionRequest request) {
        ExtractedInvoicePayload emptyPayload = new ExtractedInvoicePayload(
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                List.of(),
                List.of(),
                List.of(),
                List.of("invoiceNumber", "invoiceDate", "currencyCode", "totalAmount")
        );
        return new ModelExtractionResponse("STUB_LOCAL", "stub-no-llm-configured", emptyPayload, null, null);
    }
}
