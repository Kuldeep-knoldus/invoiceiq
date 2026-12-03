package com.nashtech.invoiceiq.extraction.api;

import com.nashtech.invoiceiq.common.application.TenantContext;
import com.nashtech.invoiceiq.extraction.domain.AiExecutionStatus;
import com.nashtech.invoiceiq.extraction.domain.ExtractionValidationStatus;
import com.nashtech.invoiceiq.extraction.infrastructure.AiExecutionEntity;
import com.nashtech.invoiceiq.extraction.infrastructure.AiExecutionJpaRepository;
import com.nashtech.invoiceiq.extraction.infrastructure.InvoiceExtractionEntity;
import com.nashtech.invoiceiq.extraction.infrastructure.InvoiceExtractionJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/invoices/{invoiceId}/extraction")
@RequiredArgsConstructor
public class ExtractionController {

    private final InvoiceExtractionJpaRepository extractionRepository;
    private final AiExecutionJpaRepository aiExecutionRepository;

    @GetMapping
    @Transactional(readOnly = true)
    public ResponseEntity<ExtractionSummaryView> getLatestExtraction(@PathVariable UUID invoiceId) {
        UUID organizationId = TenantContext.requireOrganizationId();
        Optional<InvoiceExtractionEntity> extractionOpt =
                extractionRepository.findFirstByOrganizationIdAndInvoiceIdOrderByCreatedAtDesc(organizationId, invoiceId);
        Optional<AiExecutionEntity> executionOpt =
                aiExecutionRepository.findFirstByOrganizationIdAndInvoiceIdOrderByStartedAtDesc(organizationId, invoiceId);

        if (extractionOpt.isEmpty() && executionOpt.isEmpty()) {
            return ResponseEntity.noContent().build();
        }

        InvoiceExtractionEntity extraction = extractionOpt.orElse(null);
        AiExecutionEntity execution = executionOpt.orElse(null);

        return ResponseEntity.ok(new ExtractionSummaryView(
                extraction != null ? extraction.getId() : null,
                extraction != null ? extraction.getModelProvider() : (execution != null ? execution.getProvider() : null),
                extraction != null ? extraction.getModelName() : (execution != null ? execution.getModelName() : null),
                extraction != null ? extraction.getValidationStatus() : null,
                execution != null ? execution.getStatus() : null,
                execution != null ? execution.getInputTokens() : null,
                execution != null ? execution.getOutputTokens() : null,
                execution != null ? execution.getErrorCategory() : null,
                extraction != null ? extraction.getResultJson() : Map.of(),
                extraction != null ? extraction.getCreatedAt() : (execution != null ? execution.getStartedAt() : null)
        ));
    }

    public record ExtractionSummaryView(
            UUID extractionId,
            String modelProvider,
            String modelName,
            ExtractionValidationStatus validationStatus,
            AiExecutionStatus executionStatus,
            Integer inputTokens,
            Integer outputTokens,
            String errorCategory,
            Map<String, Object> resultJson,
            Instant extractedAt
    ) {
    }
}
