package com.nashtech.invoiceiq.unit;

import com.nashtech.invoiceiq.matching.domain.MatchStatus;
import com.nashtech.invoiceiq.matching.domain.PoMatchingEngine;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class PoMatchingEngineTests {

    @Test
    void evaluatesExactPartialOutOfToleranceAndVendorMismatch() {
        UUID vendorId = UUID.randomUUID();
        UUID poLineId = UUID.randomUUID();
        UUID invLineId = UUID.randomUUID();

        var poLines = List.of(new PoMatchingEngine.PoLineInput(
                poLineId, 1, "SKU-1",
                new BigDecimal("10"), new BigDecimal("100.00"),
                new BigDecimal("0.05"), new BigDecimal("0.02")
        ));

        // Exact match
        var exact = PoMatchingEngine.evaluate(
                vendorId, "INR", new BigDecimal("1000.00"),
                List.of(new PoMatchingEngine.InvoiceLineInput(
                        invLineId, 1, "SKU-1", new BigDecimal("10"), new BigDecimal("100.00"), new BigDecimal("1000.00"))),
                vendorId, "INR", poLines
        );
        assertThat(exact.matchStatus()).isEqualTo(MatchStatus.MATCHED);

        // Partial invoicing (6 of 10)
        var partial = PoMatchingEngine.evaluate(
                vendorId, "INR", new BigDecimal("600.00"),
                List.of(new PoMatchingEngine.InvoiceLineInput(
                        invLineId, 1, "SKU-1", new BigDecimal("6"), new BigDecimal("100.00"), new BigDecimal("600.00"))),
                vendorId, "INR", poLines
        );
        assertThat(partial.matchStatus()).isEqualTo(MatchStatus.PARTIALLY_MATCHED);

        // Out of tolerance (price 110 > 102)
        var outOfTol = PoMatchingEngine.evaluate(
                vendorId, "INR", new BigDecimal("1100.00"),
                List.of(new PoMatchingEngine.InvoiceLineInput(
                        invLineId, 1, "SKU-1", new BigDecimal("10"), new BigDecimal("110.00"), new BigDecimal("1100.00"))),
                vendorId, "INR", poLines
        );
        assertThat(outOfTol.matchStatus()).isEqualTo(MatchStatus.OUT_OF_TOLERANCE);

        // Vendor mismatch
        var vendorMismatch = PoMatchingEngine.evaluate(
                UUID.randomUUID(), "INR", new BigDecimal("1000.00"),
                List.of(new PoMatchingEngine.InvoiceLineInput(
                        invLineId, 1, "SKU-1", new BigDecimal("10"), new BigDecimal("100.00"), new BigDecimal("1000.00"))),
                vendorId, "INR", poLines
        );
        assertThat(vendorMismatch.matchStatus()).isEqualTo(MatchStatus.OUT_OF_TOLERANCE);
    }
}
