package com.nashtech.invoiceiq.invoice.domain;

public enum InvoiceStatus {
    UPLOADED,
    QUEUED,
    PROCESSING,
    EXTRACTED,
    VALIDATING,
    NEEDS_REVIEW,
    READY_FOR_APPROVAL,
    PENDING_APPROVAL,
    APPROVED,
    REJECTED,
    FAILED,
    CANCELLED
}
