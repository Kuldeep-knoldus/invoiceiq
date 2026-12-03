package com.nashtech.invoiceiq.invoice.application;

import com.nashtech.invoiceiq.invoice.domain.InvoiceStatus;

import java.util.UUID;

public record InvoiceUploadResult(
        UUID invoiceId,
        UUID documentId,
        UUID processingJobId,
        InvoiceStatus status,
        boolean deduplicated
) {
}
