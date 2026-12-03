package com.nashtech.invoiceiq.extraction.application;

import com.nashtech.invoiceiq.document.application.DocumentFacade;
import com.nashtech.invoiceiq.extraction.domain.AiExecutionStatus;
import com.nashtech.invoiceiq.extraction.domain.ExtractedInvoicePayload;
import com.nashtech.invoiceiq.extraction.domain.ExtractedInvoiceSchemaValidator;
import com.nashtech.invoiceiq.extraction.infrastructure.AiExecutionEntity;
import com.nashtech.invoiceiq.extraction.infrastructure.AiExecutionJpaRepository;
import com.nashtech.invoiceiq.extraction.infrastructure.InvoiceExtractionEntity;
import com.nashtech.invoiceiq.extraction.infrastructure.InvoiceExtractionJpaRepository;
import com.nashtech.invoiceiq.extraction.infrastructure.InvoiceFieldEvidenceEntity;
import com.nashtech.invoiceiq.extraction.infrastructure.InvoiceFieldEvidenceJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ExtractionService implements ExtractionFacade {

    private static final String AGENT_CODE = "DOCUMENT_EXTRACTION";
    private static final String PROMPT_VERSION = "extract-v1";
    private static final String SCHEMA_VERSION = "invoice-schema-v1";

    private final DocumentFacade documentFacade;
    private final ModelGateway modelGateway;
    private final AiExecutionJpaRepository aiExecutionRepository;
    private final InvoiceExtractionJpaRepository extractionRepository;
    private final InvoiceFieldEvidenceJpaRepository evidenceRepository;
    private final TransactionTemplate transactionTemplate;
    private final ObjectMapper objectMapper;

    @Override
    public ExtractionResult extractAndPersist(ExtractInvoiceCommand command) {
        Instant startedAt = Instant.now();
        byte[] documentBytes = documentFacade.readObject(command.objectKey());

        // External/model call runs outside any open database transaction per ADR-005.
        ModelGateway.ModelExtractionResponse response = modelGateway.extractInvoice(
                new ModelGateway.ModelExtractionRequest(
                        command.organizationId(),
                        command.invoiceId(),
                        command.documentId(),
                        command.contentType(),
                        documentBytes,
                        PROMPT_VERSION,
                        SCHEMA_VERSION
                )
        );
        Instant completedAt = Instant.now();

        ExtractedInvoiceSchemaValidator.ValidationOutcome validationOutcome =
                ExtractedInvoiceSchemaValidator.validate(response.payload());

        return transactionTemplate.execute(ignored -> {
            UUID aiExecutionId = UUID.randomUUID();
            AiExecutionStatus execStatus = response.errorCategory() != null
                    ? AiExecutionStatus.FAILED
                    : AiExecutionStatus.SUCCEEDED;
            aiExecutionRepository.save(new AiExecutionEntity(
                    aiExecutionId,
                    command.organizationId(),
                    command.invoiceId(),
                    command.processingJobId(),
                    AGENT_CODE,
                    response.provider(),
                    response.modelName(),
                    PROMPT_VERSION,
                    SCHEMA_VERSION,
                    execStatus,
                    startedAt,
                    completedAt,
                    response.inputTokens(),
                    response.outputTokens(),
                    response.errorCategory()
            ));

            UUID extractionId = UUID.randomUUID();
            Map<String, Object> payloadMap = response.payload() != null
                    ? objectMapper.convertValue(response.payload(), new TypeReference<>() {})
                    : Map.of();

            extractionRepository.save(new InvoiceExtractionEntity(
                    extractionId,
                    command.organizationId(),
                    command.invoiceId(),
                    command.documentId(),
                    PROMPT_VERSION,
                    response.provider(),
                    response.modelName(),
                    SCHEMA_VERSION,
                    payloadMap,
                    validationOutcome.status(),
                    completedAt
            ));

            if (response.payload() != null && response.payload().fieldEvidence() != null) {
                List<InvoiceFieldEvidenceEntity> evidenceEntities = response.payload().fieldEvidence().stream()
                        .map(ev -> new InvoiceFieldEvidenceEntity(
                                UUID.randomUUID(),
                                command.organizationId(),
                                extractionId,
                                ev.fieldPath(),
                                ev.pageNumber(),
                                ev.evidenceText(),
                                ev.confidenceValue(),
                                ev.confidenceSource()
                        ))
                        .toList();
                evidenceRepository.saveAll(evidenceEntities);
            }

            return new ExtractionResult(
                    extractionId,
                    aiExecutionId,
                    validationOutcome.status(),
                    response.payload(),
                    validationOutcome.missingOrUncertainFields()
            );
        });
    }
}

