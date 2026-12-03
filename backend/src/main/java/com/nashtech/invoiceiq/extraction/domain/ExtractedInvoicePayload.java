package com.nashtech.invoiceiq.extraction.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record ExtractedInvoicePayload(
        String vendorName,
        String vendorTaxId,
        String invoiceNumber,
        LocalDate invoiceDate,
        LocalDate dueDate,
        String currencyCode,
        BigDecimal subtotalAmount,
        BigDecimal discountAmount,
        BigDecimal taxAmount,
        BigDecimal totalAmount,
        List<ExtractedLineItem> lineItems,
        List<ExtractedTaxComponent> taxes,
        List<ExtractedFieldEvidence> fieldEvidence,
        List<String> uncertainFields,
        Boolean isInvoice,
        String rejectionReason
) {
    public ExtractedInvoicePayload(
            String vendorName,
            String vendorTaxId,
            String invoiceNumber,
            LocalDate invoiceDate,
            LocalDate dueDate,
            String currencyCode,
            BigDecimal subtotalAmount,
            BigDecimal discountAmount,
            BigDecimal taxAmount,
            BigDecimal totalAmount,
            List<ExtractedLineItem> lineItems,
            List<ExtractedTaxComponent> taxes,
            List<ExtractedFieldEvidence> fieldEvidence,
            List<String> uncertainFields
    ) {
        this(
                vendorName, vendorTaxId, invoiceNumber, invoiceDate, dueDate, currencyCode,
                subtotalAmount, discountAmount, taxAmount, totalAmount,
                lineItems, taxes, fieldEvidence, uncertainFields, null, null
        );
    }
    public record ExtractedLineItem(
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

    public record ExtractedTaxComponent(
            String taxSchemeCode,
            String taxTypeCode,
            BigDecimal taxRate,
            BigDecimal taxableAmount,
            BigDecimal taxAmount,
            String jurisdictionCode
    ) {
    }

    public record ExtractedFieldEvidence(
            String fieldPath,
            Integer pageNumber,
            String evidenceText,
            BigDecimal confidenceValue,
            String confidenceSource
    ) {
    }
}
