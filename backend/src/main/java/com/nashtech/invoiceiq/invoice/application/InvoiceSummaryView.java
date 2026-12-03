package com.nashtech.invoiceiq.invoice.application;

import com.nashtech.invoiceiq.invoice.domain.InvoiceStatus;
import com.nashtech.invoiceiq.invoice.domain.SourceType;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record InvoiceSummaryView(
        UUID id,
        UUID vendorId,
        UUID documentId,
        String invoiceNumber,
        LocalDate invoiceDate,
        LocalDate dueDate,
        String currencyCode,
        BigDecimal totalAmount,
        InvoiceStatus status,
        SourceType sourceType,
        int version,
        Instant createdAt
) {
}
