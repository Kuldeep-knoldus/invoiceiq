package com.nashtech.invoiceiq.invoice.application;

import com.nashtech.invoiceiq.invoice.domain.InvoiceStatus;

import java.time.LocalDate;
import java.util.UUID;

public record InvoiceSearchFilter(
        InvoiceStatus status,
        UUID vendorId,
        String invoiceNumber,
        LocalDate fromDate,
        LocalDate toDate
) {
}
