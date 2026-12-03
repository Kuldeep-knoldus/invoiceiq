package com.nashtech.invoiceiq.invoice.application;

import com.nashtech.invoiceiq.audit.domain.ActorType;
import com.nashtech.invoiceiq.invoice.domain.InvoiceStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface InvoiceFacade {

    ProcessingInvoiceView getInvoiceForProcessing(UUID organizationId, UUID invoiceId);

    void transitionStatus(
            UUID organizationId,
            UUID invoiceId,
            InvoiceStatus targetStatus,
            ActorType actorType,
            UUID actorId,
            String reason
    );

    void applyExtractedData(UUID organizationId, UUID invoiceId, ApplyExtractedDataCommand command);

    InvoiceSummaryView createInvoiceFromPurchaseOrder(CreateInvoiceFromPoCommand command);

    record CreateInvoiceFromPoCommand(
            UUID vendorId,
            String poNumber,
            String currencyCode,
            LocalDate orderDate,
            LocalDate validUntil,
            BigDecimal totalAmount,
            List<LineItemData> lines
    ) {
    }

    List<UUID> findDuplicateInvoiceIds(
            UUID organizationId,
            UUID excludeInvoiceId,
            UUID vendorId,
            String normalizedInvoiceNumber,
            BigDecimal totalAmount
    );

    InvoiceContextView getInvoiceContext(UUID organizationId, UUID invoiceId);

    List<InvoiceLineView> getInvoiceLines(UUID organizationId, UUID invoiceId);

    List<StatusAggregate> getDashboardAggregates(UUID organizationId, Instant fromInstant, Instant toInstant);

    record StatusAggregate(
            InvoiceStatus status,
            String currencyCode,
            long count,
            BigDecimal totalAmount
    ) {
    }

    record InvoiceContextView(
            UUID invoiceId,
            UUID organizationId,
            UUID vendorId,
            String currencyCode,
            BigDecimal totalAmount,
            InvoiceStatus status,
            UUID uploadedBy
    ) {
    }

    record InvoiceLineView(
            UUID id,
            int lineNumber,
            String description,
            String vendorItemCode,
            BigDecimal quantity,
            BigDecimal unitPrice,
            BigDecimal lineTotal
    ) {
    }

    record ProcessingInvoiceView(
            UUID invoiceId,
            UUID organizationId,
            UUID vendorId,
            UUID documentId,
            String objectKey,
            String contentType,
            String currencyCode,
            InvoiceStatus status,
            UUID uploadedBy
    ) {
    }

    record ApplyExtractedDataCommand(
            String invoiceNumber,
            LocalDate invoiceDate,
            LocalDate dueDate,
            String currencyCode,
            BigDecimal subtotalAmount,
            BigDecimal discountAmount,
            BigDecimal taxAmount,
            BigDecimal totalAmount,
            List<LineItemData> lineItems,
            List<TaxData> taxes
    ) {
    }

    record LineItemData(
            int lineNumber,
            String description,
            String vendorItemCode,
            BigDecimal quantity,
            String unitOfMeasure,
            BigDecimal unitPrice,
            BigDecimal discountAmount,
            BigDecimal taxAmount,
            BigDecimal lineTotal
    ) {
    }

    record TaxData(
            String taxSchemeCode,
            String taxTypeCode,
            BigDecimal taxRate,
            BigDecimal taxableAmount,
            BigDecimal taxAmount,
            String jurisdictionCode
    ) {
    }
}
