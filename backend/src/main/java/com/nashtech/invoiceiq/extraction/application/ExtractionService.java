package com.nashtech.invoiceiq.extraction.application;

import com.nashtech.invoiceiq.document.application.DocumentFacade;
import com.nashtech.invoiceiq.document.application.DocumentInfo;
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
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Slf4j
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
        Optional<ExtractionResult> reusedForInvoice = reuseExistingInvoiceExtraction(command);
        if (reusedForInvoice.isPresent()) {
            return reusedForInvoice.get();
        }

        Optional<ExtractionResult> reusedByChecksum = reuseExtractionByChecksum(command);
        if (reusedByChecksum.isPresent()) {
            return reusedByChecksum.get();
        }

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

    private Optional<ExtractionResult> reuseExistingInvoiceExtraction(ExtractInvoiceCommand command) {
        return extractionRepository
                .findFirstByOrganizationIdAndInvoiceIdOrderByCreatedAtDesc(command.organizationId(), command.invoiceId())
                .filter(existing -> existing.getResultJson() != null && !existing.getResultJson().isEmpty())
                .map(existing -> {
                    ExtractedInvoicePayload payload =
                            objectMapper.convertValue(existing.getResultJson(), ExtractedInvoicePayload.class);
                    ExtractedInvoiceSchemaValidator.ValidationOutcome outcome =
                            ExtractedInvoiceSchemaValidator.validate(payload);
                    log.info("Reused existing extraction {} for invoice {} (skipped model call)",
                            existing.getId(), command.invoiceId());
                    return new ExtractionResult(
                            existing.getId(),
                            null,
                            outcome.status(),
                            payload,
                            outcome.missingOrUncertainFields()
                    );
                });
    }

    private Optional<ExtractionResult> reuseExtractionByChecksum(ExtractInvoiceCommand command) {
        Optional<DocumentInfo> docOpt = documentFacade.findByIdAndOrganizationId(
                command.documentId(), command.organizationId());
        if (docOpt.isEmpty() || docOpt.get().sha256Checksum() == null || docOpt.get().sha256Checksum().isBlank()) {
            return Optional.empty();
        }

        List<UUID> matchingDocIds = documentFacade.findDocumentIdsByChecksum(
                command.organizationId(), docOpt.get().sha256Checksum());
        for (UUID docId : matchingDocIds) {
            if (docId.equals(command.documentId())) {
                continue;
            }
            Optional<InvoiceExtractionEntity> cachedOpt = extractionRepository
                    .findFirstByOrganizationIdAndDocumentIdOrderByCreatedAtDesc(command.organizationId(), docId)
                    .filter(existing -> existing.getResultJson() != null && !existing.getResultJson().isEmpty());
            if (cachedOpt.isPresent()) {
                return Optional.ofNullable(persistReusedExtraction(command, cachedOpt.get()));
            }
        }
        return Optional.empty();
    }

    private ExtractionResult persistReusedExtraction(
            ExtractInvoiceCommand command,
            InvoiceExtractionEntity source
    ) {
        Instant now = Instant.now();
        ExtractedInvoicePayload payload =
                objectMapper.convertValue(source.getResultJson(), ExtractedInvoicePayload.class);
        ExtractedInvoiceSchemaValidator.ValidationOutcome validationOutcome =
                ExtractedInvoiceSchemaValidator.validate(payload);

        return transactionTemplate.execute(ignored -> {
            UUID aiExecutionId = UUID.randomUUID();
            aiExecutionRepository.save(new AiExecutionEntity(
                    aiExecutionId,
                    command.organizationId(),
                    command.invoiceId(),
                    command.processingJobId(),
                    AGENT_CODE,
                    "CACHE",
                    source.getModelName(),
                    PROMPT_VERSION,
                    SCHEMA_VERSION,
                    AiExecutionStatus.SUCCEEDED,
                    now,
                    now,
                    0,
                    0,
                    null
            ));

            UUID extractionId = UUID.randomUUID();
            extractionRepository.save(new InvoiceExtractionEntity(
                    extractionId,
                    command.organizationId(),
                    command.invoiceId(),
                    command.documentId(),
                    PROMPT_VERSION,
                    "CACHE",
                    source.getModelName(),
                    SCHEMA_VERSION,
                    source.getResultJson(),
                    validationOutcome.status(),
                    now
            ));

            log.info("Reused checksum-matched extraction {} for invoice {} (0 model tokens)",
                    source.getId(), command.invoiceId());

            return new ExtractionResult(
                    extractionId,
                    aiExecutionId,
                    validationOutcome.status(),
                    payload,
                    validationOutcome.missingOrUncertainFields()
            );
        });
    }
}

