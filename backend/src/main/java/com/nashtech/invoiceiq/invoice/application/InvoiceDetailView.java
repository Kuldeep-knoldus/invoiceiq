package com.nashtech.invoiceiq.invoice.application;

import com.nashtech.invoiceiq.document.domain.ScanStatus;
import com.nashtech.invoiceiq.invoice.domain.InvoiceStatus;
import com.nashtech.invoiceiq.invoice.domain.SourceType;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record InvoiceDetailView(
        UUID id,
        UUID organizationId,
        UUID vendorId,
        UUID documentId,
        String originalFilename,
        String contentType,
        long sizeBytes,
        ScanStatus documentScanStatus,
        String invoiceNumber,
        LocalDate invoiceDate,
        LocalDate dueDate,
        String currencyCode,
        BigDecimal totalAmount,
        InvoiceStatus status,
        SourceType sourceType,
        UUID uploadedBy,
        int version,
        Instant createdAt,
        Instant updatedAt
) {
}
