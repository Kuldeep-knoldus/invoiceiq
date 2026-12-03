package com.nashtech.invoiceiq.invoice.application;

import com.nashtech.invoiceiq.audit.application.AuditFacade;
import com.nashtech.invoiceiq.audit.application.RecordAuditEventCommand;
import com.nashtech.invoiceiq.audit.domain.ActorType;
import com.nashtech.invoiceiq.common.application.BusinessException;
import com.nashtech.invoiceiq.common.application.ConflictException;
import com.nashtech.invoiceiq.common.application.ResourceNotFoundException;
import com.nashtech.invoiceiq.common.application.TenantContext;
import com.nashtech.invoiceiq.common.domain.AuthenticatedPrincipal;
import com.nashtech.invoiceiq.document.application.DocumentFacade;
import com.nashtech.invoiceiq.document.application.DocumentInfo;
import com.nashtech.invoiceiq.document.application.ObjectStoragePort;
import com.nashtech.invoiceiq.document.domain.DocumentValidationService;
import com.nashtech.invoiceiq.invoice.api.InvoiceCorrectionRequest;
import com.nashtech.invoiceiq.invoice.domain.InvoiceStatus;
import com.nashtech.invoiceiq.invoice.domain.SourceType;
import com.nashtech.invoiceiq.invoice.infrastructure.InvoiceEntity;
import com.nashtech.invoiceiq.invoice.infrastructure.InvoiceFieldCorrectionEntity;
import com.nashtech.invoiceiq.invoice.infrastructure.InvoiceFieldCorrectionJpaRepository;
import com.nashtech.invoiceiq.invoice.infrastructure.InvoiceJpaRepository;
import com.nashtech.invoiceiq.invoice.infrastructure.InvoiceLineItemEntity;
import com.nashtech.invoiceiq.invoice.infrastructure.InvoiceLineItemJpaRepository;
import com.nashtech.invoiceiq.invoice.infrastructure.InvoicePdfGenerator;
import com.nashtech.invoiceiq.invoice.infrastructure.InvoiceQueryRepository;
import com.nashtech.invoiceiq.invoice.infrastructure.InvoiceTaxEntity;
import com.nashtech.invoiceiq.invoice.infrastructure.InvoiceTaxJpaRepository;
import com.nashtech.invoiceiq.organization.application.OrganizationFacade;
import com.nashtech.invoiceiq.organization.application.OrganizationInfo;
import com.nashtech.invoiceiq.processing.application.ProcessingJobFacade;
import com.nashtech.invoiceiq.processing.application.ProcessingJobInfo;
import com.nashtech.invoiceiq.processing.domain.JobType;
import com.nashtech.invoiceiq.vendor.application.VendorFacade;
import com.nashtech.invoiceiq.vendor.application.VendorInfo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
public class InvoiceService implements InvoiceFacade {

    private static final int MAX_PAGE_SIZE = 100;

    private final InvoiceJpaRepository invoiceRepository;
    private final InvoiceLineItemJpaRepository lineItemRepository;
    private final InvoiceTaxJpaRepository taxRepository;
    private final InvoiceFieldCorrectionJpaRepository correctionRepository;
    private final InvoiceQueryRepository invoiceQueryRepository;
    private final DocumentFacade documentFacade;
    private final VendorFacade vendorFacade;
    private final OrganizationFacade organizationFacade;
    private final ProcessingJobFacade processingJobFacade;
    private final AuditFacade auditFacade;
    private final TransactionTemplate transactionTemplate;

    public InvoiceService(
            InvoiceJpaRepository invoiceRepository,
            InvoiceLineItemJpaRepository lineItemRepository,
            InvoiceTaxJpaRepository taxRepository,
            InvoiceFieldCorrectionJpaRepository correctionRepository,
            InvoiceQueryRepository invoiceQueryRepository,
            DocumentFacade documentFacade,
            VendorFacade vendorFacade,
            OrganizationFacade organizationFacade,
            ProcessingJobFacade processingJobFacade,
            AuditFacade auditFacade,
            TransactionTemplate transactionTemplate
    ) {
        this.invoiceRepository = invoiceRepository;
        this.lineItemRepository = lineItemRepository;
        this.taxRepository = taxRepository;
        this.correctionRepository = correctionRepository;
        this.invoiceQueryRepository = invoiceQueryRepository;
        this.documentFacade = documentFacade;
        this.vendorFacade = vendorFacade;
        this.organizationFacade = organizationFacade;
        this.processingJobFacade = processingJobFacade;
        this.auditFacade = auditFacade;
        this.transactionTemplate = transactionTemplate;
    }

    @Override
    @Transactional(readOnly = true)
    public ProcessingInvoiceView getInvoiceForProcessing(UUID organizationId, UUID invoiceId) {
        InvoiceEntity entity = invoiceRepository.findByIdAndOrganizationId(invoiceId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found"));
        DocumentInfo doc = documentFacade.findByIdAndOrganizationId(entity.getDocumentId(), organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice document not found"));
        return new ProcessingInvoiceView(
                entity.getId(),
                entity.getOrganizationId(),
                entity.getVendorId(),
                entity.getDocumentId(),
                doc.objectKey(),
                doc.contentType(),
                entity.getCurrencyCode(),
                entity.getStatus(),
                entity.getUploadedBy()
        );
    }

    @Override
    @Transactional
    public void transitionStatus(
            UUID organizationId,
            UUID invoiceId,
            InvoiceStatus targetStatus,
            ActorType actorType,
            UUID actorId,
            String reason
    ) {
        InvoiceEntity entity = invoiceRepository.findByIdAndOrganizationId(invoiceId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found"));
        InvoiceStatus previous = entity.getStatus();
        entity.transitionTo(targetStatus, Instant.now());
        invoiceRepository.save(entity);

        auditFacade.recordEvent(new RecordAuditEventCommand(
                organizationId,
                actorType,
                actorId,
                "INVOICE_STATUS_CHANGED",
                "INVOICE",
                invoiceId,
                null,
                Map.of("status", previous.name()),
                Map.of("status", targetStatus.name(), "reason", reason != null ? reason : "")
        ));
    }

    @Override
    @Transactional
    public void applyExtractedData(UUID organizationId, UUID invoiceId, ApplyExtractedDataCommand command) {
        InvoiceEntity entity = invoiceRepository.findByIdAndOrganizationId(invoiceId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found"));
        Instant now = Instant.now();

        String normalizedNumber = normalizeInvoiceNumber(command.invoiceNumber());
        entity.applyExtractedHeader(
                command.invoiceNumber(),
                normalizedNumber,
                command.invoiceDate(),
                command.dueDate(),
                command.currencyCode(),
                command.subtotalAmount(),
                command.discountAmount(),
                command.taxAmount(),
                command.totalAmount(),
                now
        );
        entity.transitionTo(InvoiceStatus.EXTRACTED, now);
        entity.transitionTo(InvoiceStatus.VALIDATING, now);
        invoiceRepository.save(entity);

        taxRepository.deleteAllByOrganizationIdAndInvoiceId(organizationId, invoiceId);
        lineItemRepository.deleteAllByOrganizationIdAndInvoiceId(organizationId, invoiceId);

        if (command.lineItems() != null && !command.lineItems().isEmpty()) {
            List<InvoiceLineItemEntity> lines = command.lineItems().stream()
                    .map(li -> new InvoiceLineItemEntity(
                            UUID.randomUUID(),
                            organizationId,
                            invoiceId,
                            li.lineNumber(),
                            defaultText(li.description(), "Line item", 512),
                            li.vendorItemCode(),
                            li.quantity() != null ? li.quantity() : BigDecimal.ZERO,
                            li.unitOfMeasure(),
                            li.unitPrice() != null ? li.unitPrice() : BigDecimal.ZERO,
                            li.discountAmount() != null ? li.discountAmount() : BigDecimal.ZERO,
                            li.taxAmount() != null ? li.taxAmount() : BigDecimal.ZERO,
                            li.lineTotal() != null ? li.lineTotal() : BigDecimal.ZERO
                    ))
                    .toList();
            lineItemRepository.saveAll(lines);
        }

        if (command.taxes() != null && !command.taxes().isEmpty()) {
            List<InvoiceTaxEntity> taxes = command.taxes().stream()
                    .map(t -> new InvoiceTaxEntity(
                            UUID.randomUUID(),
                            organizationId,
                            invoiceId,
                            null,
                            defaultText(t.taxSchemeCode(), "GENERIC", 32),
                            defaultText(t.taxTypeCode(), "TAX", 32),
                            t.taxRate() != null ? t.taxRate() : BigDecimal.ZERO,
                            t.taxableAmount() != null ? t.taxableAmount() : BigDecimal.ZERO,
                            t.taxAmount() != null ? t.taxAmount() : BigDecimal.ZERO,
                            t.jurisdictionCode()
                    ))
                    .toList();
            taxRepository.saveAll(taxes);
        }
    }

    private static String defaultText(String value, String fallback, int maxLen) {
        String text = (value != null && !value.isBlank()) ? value.trim() : fallback;
        return text.length() <= maxLen ? text : text.substring(0, maxLen);
    }

    @Override
    public InvoiceSummaryView createInvoiceFromPurchaseOrder(CreateInvoiceFromPoCommand command) {
        AuthenticatedPrincipal principal = TenantContext.requirePrincipal();
        UUID organizationId = principal.organizationId();

        OrganizationInfo org = organizationFacade.requireActiveOrganization(organizationId);
        VendorInfo vendor = vendorFacade.requireActiveVendor(organizationId, command.vendorId());

        String invoiceNumber = "INV-" + command.poNumber();
        LocalDate invoiceDate = command.orderDate();
        LocalDate dueDate = command.validUntil() != null ? command.validUntil() : invoiceDate.plusDays(30);

        List<InvoicePdfGenerator.PdfLineItem> pdfLines = command.lines() != null
                ? command.lines().stream()
                        .map(l -> new InvoicePdfGenerator.PdfLineItem(
                                l.lineNumber(), l.description(), l.quantity(), l.unitPrice(), l.lineTotal()))
                        .toList()
                : List.of();
        byte[] pdfBytes = InvoicePdfGenerator.generate(new InvoicePdfGenerator.PdfInvoiceData(
                invoiceNumber,
                command.poNumber(),
                org.name(),
                vendor.legalName(),
                command.currencyCode(),
                invoiceDate,
                dueDate,
                command.totalAmount(),
                pdfLines
        ));

        String filename = invoiceNumber + ".pdf";
        DocumentValidationService.ValidatedDocument validated = documentFacade.validateDocument(
                filename, "application/pdf", pdfBytes);

        UUID documentId = UUID.randomUUID();
        UUID invoiceId = UUID.randomUUID();
        ObjectStoragePort.StoredObject storedObject = documentFacade.storeObject(
                organizationId, documentId, validated.sanitizedFilename(), validated.contentType(), pdfBytes);

        try {
            return transactionTemplate.execute(ignored -> {
                Instant now = Instant.now();
                documentFacade.persistMetadata(
                        documentId, organizationId, storedObject, validated, principal.userId());

                InvoiceEntity invoice = new InvoiceEntity(
                        invoiceId,
                        organizationId,
                        command.vendorId(),
                        documentId,
                        command.currencyCode(),
                        SourceType.MANUAL,
                        principal.userId(),
                        now
                );
                invoice.applyExtractedHeader(
                        invoiceNumber,
                        normalizeInvoiceNumber(invoiceNumber),
                        invoiceDate,
                        dueDate,
                        command.currencyCode(),
                        command.totalAmount(),
                        BigDecimal.ZERO,
                        BigDecimal.ZERO,
                        command.totalAmount(),
                        now
                );
                invoice.transitionTo(InvoiceStatus.QUEUED, now);
                invoice.transitionTo(InvoiceStatus.PROCESSING, now);
                invoice.transitionTo(InvoiceStatus.EXTRACTED, now);
                invoice.transitionTo(InvoiceStatus.VALIDATING, now);
                invoice.transitionTo(InvoiceStatus.NEEDS_REVIEW, now);
                InvoiceEntity saved = invoiceRepository.save(invoice);

                if (command.lines() != null && !command.lines().isEmpty()) {
                    List<InvoiceLineItemEntity> lines = command.lines().stream()
                            .map(li -> new InvoiceLineItemEntity(
                                    UUID.randomUUID(),
                                    organizationId,
                                    invoiceId,
                                    li.lineNumber(),
                                    li.description(),
                                    li.vendorItemCode(),
                                    li.quantity(),
                                    li.unitOfMeasure(),
                                    li.unitPrice(),
                                    li.discountAmount() != null ? li.discountAmount() : BigDecimal.ZERO,
                                    li.taxAmount() != null ? li.taxAmount() : BigDecimal.ZERO,
                                    li.lineTotal()
                            ))
                            .toList();
                    lineItemRepository.saveAll(lines);
                }

                auditFacade.recordEvent(new RecordAuditEventCommand(
                        organizationId,
                        ActorType.USER,
                        principal.userId(),
                        "INVOICE_GENERATED_FROM_PO",
                        "INVOICE",
                        invoiceId,
                        null,
                        null,
                        Map.of(
                                "poNumber", command.poNumber(),
                                "invoiceNumber", invoiceNumber,
                                "status", InvoiceStatus.NEEDS_REVIEW.name()
                        )
                ));
                return toSummary(saved);
            });
        } catch (RuntimeException ex) {
            documentFacade.deleteObjectQuietly(storedObject.objectKey());
            throw ex;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<UUID> findDuplicateInvoiceIds(
            UUID organizationId,
            UUID excludeInvoiceId,
            UUID vendorId,
            String normalizedInvoiceNumber,
            BigDecimal totalAmount
    ) {
        String normalized = normalizeInvoiceNumber(normalizedInvoiceNumber);
        if (normalized == null) {
            return List.of();
        }
        Set<UUID> matches = new LinkedHashSet<>();
        if (vendorId != null) {
            invoiceRepository.findAllByOrganizationIdAndIdNotAndVendorIdAndNormalizedInvoiceNumber(
                    organizationId, excludeInvoiceId, vendorId, normalized
            ).forEach(e -> matches.add(e.getId()));
        }
        if (totalAmount != null) {
            invoiceRepository.findAllByOrganizationIdAndIdNotAndNormalizedInvoiceNumberAndTotalAmount(
                    organizationId, excludeInvoiceId, normalized, totalAmount
            ).forEach(e -> matches.add(e.getId()));
        }
        return List.copyOf(matches);
    }

    private static String normalizeInvoiceNumber(String invoiceNumber) {
        if (invoiceNumber == null || invoiceNumber.isBlank()) {
            return null;
        }
        return invoiceNumber.trim().replaceAll("[\\s-]+", "").toUpperCase(Locale.ROOT);
    }

    @Override
    @Transactional(readOnly = true)
    public InvoiceContextView getInvoiceContext(UUID organizationId, UUID invoiceId) {
        InvoiceEntity entity = invoiceRepository.findByIdAndOrganizationId(invoiceId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found"));
        return new InvoiceContextView(
                entity.getId(),
                entity.getOrganizationId(),
                entity.getVendorId(),
                entity.getCurrencyCode(),
                entity.getTotalAmount(),
                entity.getStatus(),
                entity.getUploadedBy()
        );
    }

    @Override
    @Transactional(readOnly = true)
    public List<InvoiceLineView> getInvoiceLines(UUID organizationId, UUID invoiceId) {
        return lineItemRepository
                .findAllByOrganizationIdAndInvoiceIdOrderByLineNumberAsc(organizationId, invoiceId)
                .stream()
                .map(li -> new InvoiceLineView(
                        li.getId(),
                        li.getLineNumber(),
                        li.getDescription(),
                        li.getVendorItemCode(),
                        li.getQuantity(),
                        li.getUnitPrice(),
                        li.getLineTotal()
                ))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<StatusAggregate> getDashboardAggregates(UUID organizationId, Instant fromInstant, Instant toInstant) {
        return invoiceQueryRepository.aggregateByStatusAndCurrency(organizationId, fromInstant, toInstant);
    }

    @Transactional
    public InvoiceSummaryView applyFieldCorrections(UUID invoiceId, InvoiceCorrectionRequest request) {
        AuthenticatedPrincipal principal = TenantContext.requirePrincipal();
        UUID organizationId = principal.organizationId();
        InvoiceEntity entity = invoiceRepository.findByIdAndOrganizationId(invoiceId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found"));

        if (entity.getStatus() != InvoiceStatus.NEEDS_REVIEW) {
            throw new ConflictException("Field corrections are only allowed when invoice is NEEDS_REVIEW");
        }

        Instant now = Instant.now();
        String nextInvoiceNumber = request.invoiceNumber() != null ? request.invoiceNumber().trim() : entity.getInvoiceNumber();
        var nextInvoiceDate = request.invoiceDate() != null ? request.invoiceDate() : entity.getInvoiceDate();
        var nextDueDate = request.dueDate() != null ? request.dueDate() : entity.getDueDate();
        String nextCurrency = request.currencyCode() != null
                ? request.currencyCode().trim().toUpperCase(Locale.ROOT)
                : entity.getCurrencyCode();
        BigDecimal nextTotal = request.totalAmount() != null ? request.totalAmount() : entity.getTotalAmount();

        correctionRepository.save(new InvoiceFieldCorrectionEntity(
                UUID.randomUUID(),
                organizationId,
                invoiceId,
                "header",
                Map.of(
                        "invoiceNumber", entity.getInvoiceNumber() != null ? entity.getInvoiceNumber() : "",
                        "totalAmount", entity.getTotalAmount() != null ? entity.getTotalAmount().toString() : ""
                ),
                Map.of(
                        "invoiceNumber", nextInvoiceNumber != null ? nextInvoiceNumber : "",
                        "totalAmount", nextTotal != null ? nextTotal.toString() : ""
                ),
                principal.userId(),
                request.reason(),
                now
        ));

        entity.applyExtractedHeader(
                nextInvoiceNumber,
                normalizeInvoiceNumber(nextInvoiceNumber),
                nextInvoiceDate,
                nextDueDate,
                nextCurrency,
                entity.getTotalAmount(),
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                nextTotal,
                now
        );
        entity.transitionTo(InvoiceStatus.VALIDATING, now);
        entity.transitionTo(InvoiceStatus.READY_FOR_APPROVAL, now);
        InvoiceEntity saved = invoiceRepository.save(entity);

        auditFacade.recordEvent(new RecordAuditEventCommand(
                organizationId,
                ActorType.USER,
                principal.userId(),
                "INVOICE_FIELDS_CORRECTED",
                "INVOICE",
                invoiceId,
                null,
                null,
                Map.of("reason", request.reason() != null ? request.reason() : "", "status", saved.getStatus().name())
        ));

        return toSummary(saved);
    }

    public InvoiceUploadResult uploadInvoice(MultipartFile file, UUID vendorId, String idempotencyKeyHeader) {
        AuthenticatedPrincipal principal = TenantContext.requirePrincipal();
        UUID organizationId = principal.organizationId();

        byte[] content = readBytes(file);
        DocumentValidationService.ValidatedDocument validated = documentFacade.validateDocument(
                file.getOriginalFilename(),
                file.getContentType(),
                content
        );

        String currencyCode = resolveCurrencyCode(organizationId, vendorId);

        if (idempotencyKeyHeader != null && !idempotencyKeyHeader.isBlank()) {
            String trimmedKey = idempotencyKeyHeader.trim();
            Optional<ProcessingJobInfo> existingJob = processingJobFacade
                    .findByOrganizationIdAndIdempotencyKey(organizationId, trimmedKey);
            if (existingJob.isPresent()) {
                ProcessingJobInfo job = existingJob.get();
                InvoiceEntity existingInvoice = invoiceRepository
                        .findByIdAndOrganizationId(job.invoiceId(), organizationId)
                        .orElseThrow(() -> new ResourceNotFoundException("Invoice not found"));
                return new InvoiceUploadResult(
                        existingInvoice.getId(),
                        existingInvoice.getDocumentId(),
                        job.id(),
                        existingInvoice.getStatus(),
                        true
                );
            }
        }

        UUID documentId = UUID.randomUUID();
        UUID invoiceId = UUID.randomUUID();
        String effectiveIdempotencyKey = (idempotencyKeyHeader != null && !idempotencyKeyHeader.isBlank())
                ? idempotencyKeyHeader.trim()
                : "upload-" + invoiceId;

        // Store object outside the database transaction per architecture guidelines.
        ObjectStoragePort.StoredObject storedObject = documentFacade.storeObject(
                organizationId,
                documentId,
                validated.sanitizedFilename(),
                validated.contentType(),
                content
        );

        try {
            return transactionTemplate.execute(ignored -> {
                Instant now = Instant.now();
                documentFacade.persistMetadata(
                        documentId,
                        organizationId,
                        storedObject,
                        validated,
                        principal.userId()
                );

                InvoiceEntity invoice = new InvoiceEntity(
                        invoiceId,
                        organizationId,
                        vendorId,
                        documentId,
                        currencyCode,
                        SourceType.WEB_UPLOAD,
                        principal.userId(),
                        now
                );
                invoice.transitionTo(InvoiceStatus.QUEUED, now);
                invoiceRepository.save(invoice);

                ProcessingJobInfo job = processingJobFacade.enqueueJob(
                        organizationId,
                        invoiceId,
                        JobType.EXTRACT_AND_VALIDATE,
                        effectiveIdempotencyKey
                );

                auditFacade.recordEvent(new RecordAuditEventCommand(
                        organizationId,
                        ActorType.USER,
                        principal.userId(),
                        "INVOICE_UPLOADED",
                        "INVOICE",
                        invoiceId,
                        effectiveIdempotencyKey,
                        null,
                        Map.of("documentId", documentId.toString(), "status", invoice.getStatus().name())
                ));

                return new InvoiceUploadResult(invoiceId, documentId, job.id(), invoice.getStatus(), false);
            });
        } catch (RuntimeException ex) {
            documentFacade.deleteObjectQuietly(storedObject.objectKey());
            throw ex;
        }
    }

    @Transactional(readOnly = true)
    public Page<InvoiceSummaryView> listInvoices(InvoiceSearchFilter filter, Pageable pageable) {
        UUID organizationId = TenantContext.requireOrganizationId();
        int boundedSize = Math.min(Math.max(1, pageable.getPageSize()), MAX_PAGE_SIZE);
        Pageable boundedPageable = PageRequest.of(pageable.getPageNumber(), boundedSize, pageable.getSort());
        return invoiceQueryRepository.search(organizationId, filter, boundedPageable);
    }

    @Transactional(readOnly = true)
    public InvoiceDetailView getInvoice(UUID invoiceId) {
        UUID organizationId = TenantContext.requireOrganizationId();
        InvoiceEntity entity = invoiceRepository.findByIdAndOrganizationId(invoiceId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found"));
        DocumentInfo doc = documentFacade.findByIdAndOrganizationId(entity.getDocumentId(), organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice document not found"));

        return new InvoiceDetailView(
                entity.getId(),
                entity.getOrganizationId(),
                entity.getVendorId(),
                entity.getDocumentId(),
                doc.originalFilename(),
                doc.contentType(),
                doc.sizeBytes(),
                doc.scanStatus(),
                entity.getInvoiceNumber(),
                entity.getInvoiceDate(),
                entity.getDueDate(),
                entity.getCurrencyCode(),
                entity.getTotalAmount(),
                entity.getStatus(),
                entity.getSourceType(),
                entity.getUploadedBy(),
                entity.getVersion(),
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }

    @Transactional(readOnly = true)
    public InvoiceDocumentContent getInvoiceDocument(UUID invoiceId) {
        UUID organizationId = TenantContext.requireOrganizationId();
        InvoiceEntity entity = invoiceRepository.findByIdAndOrganizationId(invoiceId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found"));
        DocumentInfo doc = documentFacade.findByIdAndOrganizationId(entity.getDocumentId(), organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice document not found"));
        byte[] content = documentFacade.readObject(doc.objectKey());
        return new InvoiceDocumentContent(doc.originalFilename(), doc.contentType(), content);
    }

    public record InvoiceDocumentContent(
            String filename,
            String contentType,
            byte[] content
    ) {
    }

    @Transactional
    public InvoiceSummaryView cancelInvoice(UUID invoiceId) {
        AuthenticatedPrincipal principal = TenantContext.requirePrincipal();
        UUID organizationId = principal.organizationId();
        InvoiceEntity entity = invoiceRepository.findByIdAndOrganizationId(invoiceId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found"));

        InvoiceStatus previous = entity.getStatus();
        try {
            entity.transitionTo(InvoiceStatus.CANCELLED, Instant.now());
        } catch (IllegalStateException ex) {
            throw new ConflictException(ex.getMessage());
        }
        InvoiceEntity saved = invoiceRepository.save(entity);

        auditFacade.recordEvent(new RecordAuditEventCommand(
                organizationId,
                ActorType.USER,
                principal.userId(),
                "INVOICE_CANCELLED",
                "INVOICE",
                saved.getId(),
                null,
                Map.of("status", previous.name()),
                Map.of("status", saved.getStatus().name())
        ));

        return toSummary(saved);
    }

    private String resolveCurrencyCode(UUID organizationId, UUID vendorId) {
        if (vendorId != null) {
            VendorInfo vendor = vendorFacade.requireActiveVendor(organizationId, vendorId);
            return vendor.defaultCurrencyCode();
        }
        return organizationFacade.requireActiveOrganization(organizationId).defaultCurrencyCode();
    }

    private static byte[] readBytes(MultipartFile file) {
        if (file == null) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_DOCUMENT", "File is required");
        }
        try {
            return file.getBytes();
        } catch (IOException ex) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_DOCUMENT", "Failed to read uploaded file");
        }
    }

    private static InvoiceSummaryView toSummary(InvoiceEntity entity) {
        return new InvoiceSummaryView(
                entity.getId(),
                entity.getVendorId(),
                entity.getDocumentId(),
                entity.getInvoiceNumber(),
                entity.getInvoiceDate(),
                entity.getDueDate(),
                entity.getCurrencyCode(),
                entity.getTotalAmount(),
                entity.getStatus(),
                entity.getSourceType(),
                entity.getVersion(),
                entity.getCreatedAt()
        );
    }
}

