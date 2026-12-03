package com.nashtech.invoiceiq.unit;

import com.nashtech.invoiceiq.duplicate.domain.DuplicatePair;
import com.nashtech.invoiceiq.extraction.domain.ExtractedInvoicePayload;
import com.nashtech.invoiceiq.extraction.domain.ExtractedInvoiceSchemaValidator;
import com.nashtech.invoiceiq.extraction.domain.ExtractionValidationStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ExtractedInvoiceAndDuplicateUnitTests {

    @Test
    void validatesExtractedPayloadAsValidPartialOrInvalid() {
        var valid = new ExtractedInvoicePayload(
                "Vendor", null, "INV-1", LocalDate.of(2026, 11, 1), null, "INR",
                new BigDecimal("100.00"), BigDecimal.ZERO, BigDecimal.ZERO, new BigDecimal("100.00"),
                List.of(), List.of(), List.of(), List.of()
        );
        assertThat(ExtractedInvoiceSchemaValidator.validate(valid).status())
                .isEqualTo(ExtractionValidationStatus.VALID);

        var partial = new ExtractedInvoicePayload(
                "Vendor", null, null, LocalDate.of(2026, 11, 1), null, "INR",
                null, null, null, new BigDecimal("100.00"),
                List.of(), List.of(), List.of(), List.of()
        );
        var partialOutcome = ExtractedInvoiceSchemaValidator.validate(partial);
        assertThat(partialOutcome.status()).isEqualTo(ExtractionValidationStatus.PARTIAL);
        assertThat(partialOutcome.missingOrUncertainFields()).contains("invoiceNumber");

        var invalid = new ExtractedInvoicePayload(
                "Vendor", null, "INV-2", LocalDate.of(2026, 11, 1), null, "BAD",
                null, null, null, new BigDecimal("-10.00"),
                List.of(), List.of(), List.of(), List.of()
        );
        assertThat(ExtractedInvoiceSchemaValidator.validate(invalid).status())
                .isEqualTo(ExtractionValidationStatus.INVALID);

        var notAnInvoice = new ExtractedInvoicePayload(
                null, null, null, null, null, null,
                null, null, null, null,
                List.of(), List.of(), List.of(), List.of(),
                false, "Uploaded file is a personal photo, not an invoice"
        );
        var notInvoiceOutcome = ExtractedInvoiceSchemaValidator.validate(notAnInvoice);
        assertThat(notInvoiceOutcome.status()).isEqualTo(ExtractionValidationStatus.INVALID);
        assertThat(notInvoiceOutcome.missingOrUncertainFields()).containsExactly("notAnInvoice");
    }

    @Test
    void canonicalizesDuplicatePairOrderAndRejectsSelfPair() {
        UUID highBitId = UUID.fromString("edb1c0f9-a9bf-482a-8b76-7e8e60859ae5");
        UUID lowBitId = UUID.fromString("652a8ccd-51e7-49e9-93d8-bf4fd06469b6");

        DuplicatePair p1 = new DuplicatePair(highBitId, lowBitId);
        DuplicatePair p2 = new DuplicatePair(lowBitId, highBitId);

        assertThat(p1).isEqualTo(p2);
        assertThat(p1.firstInvoiceId()).isEqualTo(lowBitId);
        assertThat(p1.secondInvoiceId()).isEqualTo(highBitId);

        assertThatThrownBy(() -> new DuplicatePair(lowBitId, lowBitId))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
