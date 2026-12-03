package com.nashtech.invoiceiq.unit;

import com.nashtech.invoiceiq.invoice.infrastructure.InvoicePdfGenerator;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class InvoicePdfGeneratorTests {

    @Test
    void generatesValidPdfContainingInvoiceAndPoDetails() {
        byte[] pdf = InvoicePdfGenerator.generate(new InvoicePdfGenerator.PdfInvoiceData(
                "INV-PO-2026-001",
                "PO-2026-001",
                "Acme Corp",
                "Nimbus Cloud Pvt Ltd",
                "INR",
                LocalDate.of(2026, 12, 3),
                LocalDate.of(2027, 1, 2),
                new BigDecimal("1000.00"),
                List.of(new InvoicePdfGenerator.PdfLineItem(
                        1,
                        "Cloud Hosting",
                        new BigDecimal("2"),
                        new BigDecimal("500.00"),
                        new BigDecimal("1000.00")
                ))
        ));

        String text = new String(pdf, StandardCharsets.US_ASCII);
        assertThat(text).startsWith("%PDF-1.4");
        assertThat(text).contains("xref");
        assertThat(text).contains("INV-PO-2026-001");
        assertThat(text).contains("PO-2026-001");
        assertThat(text).contains("Cloud Hosting");
        assertThat(text).endsWith("%%EOF\n");
    }
}
