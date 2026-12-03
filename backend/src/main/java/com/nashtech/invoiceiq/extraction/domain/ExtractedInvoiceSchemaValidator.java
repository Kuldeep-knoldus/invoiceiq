package com.nashtech.invoiceiq.extraction.domain;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Deterministic schema and sanity validation of untrusted LLM extraction output.
 * Never guesses missing values; marks missing or uncertain fields for human review.
 */
public final class ExtractedInvoiceSchemaValidator {

    private static final Pattern CURRENCY_PATTERN = Pattern.compile("^[A-Z]{3}$");

    private ExtractedInvoiceSchemaValidator() {
    }

    public static ValidationOutcome validate(ExtractedInvoicePayload payload) {
        if (payload == null) {
            return new ValidationOutcome(ExtractionValidationStatus.INVALID, List.of("payload"));
        }
        if (Boolean.FALSE.equals(payload.isInvoice())) {
            return new ValidationOutcome(ExtractionValidationStatus.INVALID, List.of("notAnInvoice"));
        }

        List<String> issues = new ArrayList<>();
        boolean structurallyInvalid = false;

        if (payload.currencyCode() != null && !CURRENCY_PATTERN.matcher(payload.currencyCode()).matches()) {
            issues.add("currencyCode");
            structurallyInvalid = true;
        }
        if (isNegative(payload.subtotalAmount()) || isNegative(payload.discountAmount())
                || isNegative(payload.taxAmount()) || isNegative(payload.totalAmount())) {
            issues.add("negativeAmounts");
            structurallyInvalid = true;
        }

        if (payload.lineItems() != null) {
            for (ExtractedInvoicePayload.ExtractedLineItem item : payload.lineItems()) {
                if (item.description() == null || item.description().isBlank()
                        || isNegative(item.quantity()) || isNegative(item.unitPrice()) || isNegative(item.lineTotal())) {
                    issues.add("lineItem." + item.lineNumber());
                    structurallyInvalid = true;
                }
            }
        }

        if (structurallyInvalid) {
            return new ValidationOutcome(ExtractionValidationStatus.INVALID, List.copyOf(issues));
        }

        if (payload.invoiceNumber() == null || payload.invoiceNumber().isBlank()) {
            issues.add("invoiceNumber");
        }
        if (payload.invoiceDate() == null) {
            issues.add("invoiceDate");
        }
        if (payload.currencyCode() == null) {
            issues.add("currencyCode");
        }
        if (payload.totalAmount() == null) {
            issues.add("totalAmount");
        }
        if (payload.uncertainFields() != null) {
            issues.addAll(payload.uncertainFields());
        }

        ExtractionValidationStatus status = issues.isEmpty()
                ? ExtractionValidationStatus.VALID
                : ExtractionValidationStatus.PARTIAL;
        return new ValidationOutcome(status, List.copyOf(issues));
    }

    private static boolean isNegative(BigDecimal value) {
        return value != null && value.signum() < 0;
    }

    public record ValidationOutcome(
            ExtractionValidationStatus status,
            List<String> missingOrUncertainFields
    ) {
    }
}
