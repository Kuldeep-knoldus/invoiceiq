package com.nashtech.invoiceiq.invoice.api;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record InvoiceCorrectionRequest(
        @Size(max = 128) String invoiceNumber,
        LocalDate invoiceDate,
        LocalDate dueDate,
        @Size(min = 3, max = 3) String currencyCode,
        @DecimalMin("0.00") BigDecimal totalAmount,
        @Size(max = 512) String reason
) {
}
