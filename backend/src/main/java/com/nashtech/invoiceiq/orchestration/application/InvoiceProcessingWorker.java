package com.nashtech.invoiceiq.orchestration.application;

import com.nashtech.invoiceiq.audit.domain.ActorType;
import com.nashtech.invoiceiq.common.application.TenantContext;
import com.nashtech.invoiceiq.duplicate.application.DuplicateFacade;
import com.nashtech.invoiceiq.extraction.application.ExtractionFacade;
import com.nashtech.invoiceiq.extraction.domain.ExtractedInvoicePayload;
import com.nashtech.invoiceiq.extraction.domain.ExtractionValidationStatus;
import com.nashtech.invoiceiq.invoice.application.InvoiceFacade;
import com.nashtech.invoiceiq.invoice.domain.InvoiceStatus;
import com.nashtech.invoiceiq.notification.application.NotificationService;
import com.nashtech.invoiceiq.organization.application.OrganizationFacade;
import com.nashtech.invoiceiq.organization.application.OrganizationInfo;
import com.nashtech.invoiceiq.processing.application.ProcessingJobFacade;
import com.nashtech.invoiceiq.processing.application.ProcessingJobInfo;
import com.nashtech.invoiceiq.validation.application.ValidationFacade;
import com.nashtech.invoiceiq.validation.domain.ValidationRuleEngine;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Durable invoice processing orchestrator (ADR-005).
 * Claims one job via SKIP LOCKED, runs extraction outside DB transactions,
 * and persists validation, duplicate candidates, and invoice state transitions.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class InvoiceProcessingWorker {

    private static final Duration DEFAULT_LEASE = Duration.ofMinutes(5);

    private final ProcessingJobFacade processingJobFacade;
    private final InvoiceFacade invoiceFacade;
    private final OrganizationFacade organizationFacade;
    private final ExtractionFacade extractionFacade;
    private final ValidationFacade validationFacade;
    private final DuplicateFacade duplicateFacade;
    private final NotificationService notificationService;

    public boolean processNextAvailableJob(String workerId) {
        Optional<ProcessingJobInfo> claimed = processingJobFacade.claimNextJob(workerId, DEFAULT_LEASE);
        if (claimed.isEmpty()) {
            return false;
        }
        ProcessingJobInfo job = claimed.get();
        TenantContext.runWithOrganization(job.organizationId(), () -> {
            executeJob(job);
            return null;
        });
        return true;
    }

    private void executeJob(ProcessingJobInfo job) {
        UUID orgId = job.organizationId();
        UUID invoiceId = job.invoiceId();
        try {
            InvoiceFacade.ProcessingInvoiceView invoice = invoiceFacade.getInvoiceForProcessing(orgId, invoiceId);
            if (invoice.status() == InvoiceStatus.QUEUED) {
                invoiceFacade.transitionStatus(orgId, invoiceId, InvoiceStatus.PROCESSING,
                        ActorType.WORKER, null, "Claimed by worker " + job.lockedBy());
            }

            ExtractionFacade.ExtractionResult extraction = extractionFacade.extractAndPersist(
                    new ExtractionFacade.ExtractInvoiceCommand(
                            orgId,
                            invoiceId,
                            invoice.documentId(),
                            job.id(),
                            invoice.objectKey(),
                            invoice.contentType()
                    )
            );

            ExtractedInvoicePayload payload = extraction.payload();
            if (extraction.validationStatus() == ExtractionValidationStatus.INVALID) {
                String invalidReason = (payload != null && payload.rejectionReason() != null && !payload.rejectionReason().isBlank())
                        ? payload.rejectionReason().trim()
                        : "Uploaded document is not a valid invoice or failed structural validation.";
                invoiceFacade.transitionStatus(orgId, invoiceId, InvoiceStatus.FAILED,
                        ActorType.WORKER, null, invalidReason);
                processingJobFacade.markCompleted(job.id());
                notifyUploader(orgId, invoice.uploadedBy(), "INVOICE_INVALID",
                        "Invalid Invoice Uploaded", invalidReason);
                log.info("Processing job {} marked invoice {} as FAILED (invalid/non-invoice): {}",
                        job.id(), invoiceId, invalidReason);
                return;
            }

            invoiceFacade.applyExtractedData(orgId, invoiceId, toApplyCommand(payload));

            OrganizationInfo org = organizationFacade.requireActiveOrganization(orgId);
            ValidationFacade.ValidationSummary validation = validationFacade.validateAndPersist(
                    orgId,
                    invoiceId,
                    toValidationInput(org.defaultCountryCode(), payload)
            );

            int duplicateCount = detectAndRecordDuplicates(orgId, invoiceId, invoice.vendorId(), payload);

            boolean needsReview = extraction.validationStatus() != ExtractionValidationStatus.VALID
                    || validation.hasFindings()
                    || duplicateCount > 0;
            InvoiceStatus nextStatus = needsReview ? InvoiceStatus.NEEDS_REVIEW : InvoiceStatus.READY_FOR_APPROVAL;
            String reason = needsReview ? "Routed for review after extraction/validation" : "Passed automated checks";

            invoiceFacade.transitionStatus(orgId, invoiceId, nextStatus, ActorType.WORKER, null, reason);
            if (needsReview) {
                String invoiceLabel = (payload != null && payload.invoiceNumber() != null && !payload.invoiceNumber().isBlank())
                        ? payload.invoiceNumber()
                        : invoiceId.toString();
                notifyUploader(orgId, invoice.uploadedBy(), "INVOICE_NEEDS_REVIEW",
                        "Invoice Requires Review",
                        "Invoice " + invoiceLabel + " was read but requires human review before approval.");
            }
            processingJobFacade.markCompleted(job.id());
            log.info("Processing job {} completed for invoice {} -> status={} (provider={}, model={})",
                    job.id(), invoiceId, nextStatus, extraction.validationStatus(), job.lockedBy());
        } catch (Exception ex) {
            log.warn("Processing job {} failed for invoice {}: {}", job.id(), invoiceId, ex.getMessage());
            boolean retryable = !(ex instanceof IllegalArgumentException || ex instanceof IllegalStateException);
            processingJobFacade.markFailed(job.id(), "PROCESSING_ERROR", ex.getMessage(), retryable);
        }
    }

    private void notifyUploader(UUID orgId, UUID uploadedBy, String type, String title, String body) {
        if (uploadedBy != null) {
            notificationService.sendNotification(orgId, uploadedBy, type, title, body);
        }
    }

    private int detectAndRecordDuplicates(
            UUID orgId,
            UUID invoiceId,
            UUID vendorId,
            ExtractedInvoicePayload payload
    ) {
        if (payload == null || payload.invoiceNumber() == null || payload.invoiceNumber().isBlank()) {
            return 0;
        }
        List<UUID> candidateIds = invoiceFacade.findDuplicateInvoiceIds(
                orgId, invoiceId, vendorId, payload.invoiceNumber(), payload.totalAmount()
        );
        if (candidateIds.isEmpty()) {
            return 0;
        }
        List<DuplicateFacade.CandidateMatch> matches = candidateIds.stream()
                .map(cid -> new DuplicateFacade.CandidateMatch(
                        cid,
                        "EXACT_INVOICE_NUMBER_SIGNAL",
                        new BigDecimal("1.0000"),
                        Map.of("invoiceNumber", payload.invoiceNumber())
                ))
                .toList();
        return duplicateFacade.recordCandidates(orgId, invoiceId, matches);
    }

    private static InvoiceFacade.ApplyExtractedDataCommand toApplyCommand(ExtractedInvoicePayload payload) {
        if (payload == null) {
            return new InvoiceFacade.ApplyExtractedDataCommand(
                    null, null, null, null, null, null, null, null, List.of(), List.of());
        }
        List<InvoiceFacade.LineItemData> lines = payload.lineItems() != null
                ? payload.lineItems().stream().map(li -> new InvoiceFacade.LineItemData(
                        li.lineNumber(), li.description(), li.vendorItemCode(), li.quantity(),
                        li.unitOfMeasure(), li.unitPrice(), li.discountAmount(), li.taxAmount(), li.lineTotal()))
                .toList()
                : List.of();
        List<InvoiceFacade.TaxData> taxes = payload.taxes() != null
                ? payload.taxes().stream().map(t -> new InvoiceFacade.TaxData(
                        t.taxSchemeCode(), t.taxTypeCode(), t.taxRate(),
                        t.taxableAmount(), t.taxAmount(), t.jurisdictionCode()))
                .toList()
                : List.of();
        return new InvoiceFacade.ApplyExtractedDataCommand(
                payload.invoiceNumber(),
                payload.invoiceDate(),
                payload.dueDate(),
                payload.currencyCode(),
                payload.subtotalAmount(),
                payload.discountAmount(),
                payload.taxAmount(),
                payload.totalAmount(),
                lines,
                taxes
        );
    }

    private static ValidationRuleEngine.InvoiceValidationInput toValidationInput(
            String countryCode,
            ExtractedInvoicePayload payload
    ) {
        if (payload == null) {
            return new ValidationRuleEngine.InvoiceValidationInput(
                    countryCode, null, null, null, null, null, null, null, null, null, List.of(), List.of());
        }
        List<ValidationRuleEngine.LineItemInput> lines = payload.lineItems() != null
                ? payload.lineItems().stream().map(li -> new ValidationRuleEngine.LineItemInput(
                        li.lineNumber(), li.quantity(), li.unitPrice(),
                        li.discountAmount(), li.taxAmount(), li.lineTotal()))
                .toList()
                : List.of();
        List<ValidationRuleEngine.TaxInput> taxes = payload.taxes() != null
                ? payload.taxes().stream().map(t -> new ValidationRuleEngine.TaxInput(
                        t.taxSchemeCode(), t.taxTypeCode(), t.taxRate(), t.taxableAmount(), t.taxAmount()))
                .toList()
                : List.of();
        return new ValidationRuleEngine.InvoiceValidationInput(
                countryCode,
                payload.vendorTaxId(),
                payload.invoiceNumber(),
                payload.invoiceDate(),
                payload.dueDate(),
                payload.currencyCode(),
                payload.subtotalAmount(),
                payload.discountAmount(),
                payload.taxAmount(),
                payload.totalAmount(),
                lines,
                taxes
        );
    }
}
