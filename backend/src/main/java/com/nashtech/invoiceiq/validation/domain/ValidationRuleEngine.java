package com.nashtech.invoiceiq.validation.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Pure deterministic invoice & tax validation engine (ADR-009).
 */
public final class ValidationRuleEngine {

    private static final BigDecimal MONEY_TOLERANCE = new BigDecimal("0.01");
    private static final BigDecimal TAX_TOLERANCE = new BigDecimal("0.02");
    private static final Pattern INDIAN_GSTIN_PATTERN =
            Pattern.compile("^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z][1-9A-Z]Z[0-9A-Z]$");

    private ValidationRuleEngine() {
    }

    public static List<FindingSpec> evaluate(InvoiceValidationInput input, List<ActiveTaxRule> activeTaxRules) {
        List<FindingSpec> findings = new ArrayList<>();

        if (isBlank(input.invoiceNumber())) {
            findings.add(error("REQUIRED_INVOICE_NUMBER", "Invoice number is missing",
                    Map.of("required", true), Map.of("value", "")));
        }
        if (input.invoiceDate() == null) {
            findings.add(error("REQUIRED_INVOICE_DATE", "Invoice date is missing",
                    Map.of("required", true), Map.of()));
        }
        if (isBlank(input.currencyCode())) {
            findings.add(error("REQUIRED_CURRENCY", "Currency code is missing",
                    Map.of("required", true), Map.of()));
        }
        if (input.totalAmount() == null) {
            findings.add(error("REQUIRED_TOTAL_AMOUNT", "Total amount is missing",
                    Map.of("required", true), Map.of()));
        }

        if (input.invoiceDate() != null && input.dueDate() != null && input.dueDate().isBefore(input.invoiceDate())) {
            findings.add(error("DATE_ORDERING", "Due date cannot be earlier than invoice date",
                    Map.of("minDueDate", input.invoiceDate().toString()),
                    Map.of("dueDate", input.dueDate().toString())));
        }

        if (!isBlank(input.vendorTaxId()) && "IN".equalsIgnoreCase(input.countryCode())) {
            if (!INDIAN_GSTIN_PATTERN.matcher(input.vendorTaxId().trim()).matches()) {
                findings.add(error("IN_GST_TAX_ID_FORMAT", "Vendor GSTIN format is invalid",
                        Map.of("pattern", "15-char Indian GSTIN"),
                        Map.of("vendorTaxId", input.vendorTaxId())));
            }
        }

        validateLineItems(input, findings);
        validateHeaderTotals(input, findings);
        validateTaxes(input, activeTaxRules, findings);

        return List.copyOf(findings);
    }

    private static void validateLineItems(InvoiceValidationInput input, List<FindingSpec> findings) {
        if (input.lineItems() == null || input.lineItems().isEmpty()) {
            return;
        }
        BigDecimal lineSubtotalSum = BigDecimal.ZERO;
        for (LineItemInput line : input.lineItems()) {
            if (line.quantity() != null && line.unitPrice() != null && line.lineTotal() != null) {
                BigDecimal discount = zeroIfNull(line.discountAmount());
                BigDecimal tax = zeroIfNull(line.taxAmount());
                BigDecimal net = line.quantity().multiply(line.unitPrice()).subtract(discount);
                BigDecimal expectedTotal = net.add(tax).setScale(2, RoundingMode.HALF_UP);
                lineSubtotalSum = lineSubtotalSum.add(net);
                if (expectedTotal.subtract(line.lineTotal()).abs().compareTo(MONEY_TOLERANCE) > 0) {
                    findings.add(error("LINE_ITEM_ARITHMETIC",
                            "Line " + line.lineNumber() + " total does not match quantity * unitPrice - discount + tax",
                            Map.of("expectedLineTotal", expectedTotal),
                            Map.of("actualLineTotal", line.lineTotal())));
                }
            }
        }
        if (input.subtotalAmount() != null) {
            BigDecimal expectedSubtotal = lineSubtotalSum.setScale(2, RoundingMode.HALF_UP);
            if (expectedSubtotal.subtract(input.subtotalAmount()).abs().compareTo(new BigDecimal("0.05")) > 0) {
                findings.add(warning("LINE_SUM_RECONCILIATION",
                        "Sum of line item net amounts differs from header subtotal",
                        Map.of("lineSum", expectedSubtotal),
                        Map.of("subtotalAmount", input.subtotalAmount())));
            }
        }
    }

    private static void validateHeaderTotals(InvoiceValidationInput input, List<FindingSpec> findings) {
        if (input.subtotalAmount() != null && input.totalAmount() != null) {
            BigDecimal discount = zeroIfNull(input.discountAmount());
            BigDecimal tax = zeroIfNull(input.taxAmount());
            BigDecimal expectedTotal = input.subtotalAmount().subtract(discount).add(tax)
                    .setScale(2, RoundingMode.HALF_UP);
            if (expectedTotal.subtract(input.totalAmount()).abs().compareTo(MONEY_TOLERANCE) > 0) {
                findings.add(error("HEADER_TOTAL_RECONCILIATION",
                        "Header totalAmount does not equal subtotal - discount + tax",
                        Map.of("expectedTotal", expectedTotal),
                        Map.of("actualTotal", input.totalAmount())));
            }
        }
    }

    private static void validateTaxes(
            InvoiceValidationInput input,
            List<ActiveTaxRule> activeTaxRules,
            List<FindingSpec> findings
    ) {
        if (input.taxes() == null || input.taxes().isEmpty()) {
            return;
        }
        for (TaxInput tax : input.taxes()) {
            if (tax.taxableAmount() != null && tax.taxRate() != null && tax.taxAmount() != null) {
                BigDecimal expectedTax = tax.taxableAmount().multiply(tax.taxRate()).setScale(2, RoundingMode.HALF_UP);
                if (expectedTax.subtract(tax.taxAmount()).abs().compareTo(TAX_TOLERANCE) > 0) {
                    findings.add(error("TAX_CALCULATION_MISMATCH",
                            "Tax amount for " + tax.taxTypeCode() + " does not match taxableAmount * taxRate",
                            Map.of("expectedTaxAmount", expectedTax),
                            Map.of("actualTaxAmount", tax.taxAmount())));
                }
            }
            if (activeTaxRules != null && !activeTaxRules.isEmpty() && tax.taxRate() != null) {
                List<ActiveTaxRule> matchingSchemeType = activeTaxRules.stream()
                        .filter(r -> r.taxSchemeCode().equalsIgnoreCase(tax.taxSchemeCode())
                                && r.taxTypeCode().equalsIgnoreCase(tax.taxTypeCode()))
                        .toList();
                if (!matchingSchemeType.isEmpty()) {
                    boolean rateMatched = matchingSchemeType.stream()
                            .anyMatch(r -> r.taxRate().compareTo(tax.taxRate()) == 0);
                    if (!rateMatched) {
                        findings.add(warning("TAX_RULE_UNCONFIGURED_RATE",
                                "Tax rate " + tax.taxRate() + " for " + tax.taxTypeCode()
                                        + " is not in active configured demonstration rules",
                                Map.of("taxTypeCode", tax.taxTypeCode()),
                                Map.of("taxRate", tax.taxRate())));
                    }
                }
            }
        }
    }

    private static BigDecimal zeroIfNull(BigDecimal value) {
        return value != null ? value : BigDecimal.ZERO;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static FindingSpec error(String code, String message, Map<String, Object> expected, Map<String, Object> actual) {
        return new FindingSpec(code, ValidationSeverity.ERROR, message, expected, actual);
    }

    private static FindingSpec warning(String code, String message, Map<String, Object> expected, Map<String, Object> actual) {
        return new FindingSpec(code, ValidationSeverity.WARNING, message, expected, actual);
    }

    public record InvoiceValidationInput(
            String countryCode,
            String vendorTaxId,
            String invoiceNumber,
            LocalDate invoiceDate,
            LocalDate dueDate,
            String currencyCode,
            BigDecimal subtotalAmount,
            BigDecimal discountAmount,
            BigDecimal taxAmount,
            BigDecimal totalAmount,
            List<LineItemInput> lineItems,
            List<TaxInput> taxes
    ) {
    }

    public record LineItemInput(
            int lineNumber,
            BigDecimal quantity,
            BigDecimal unitPrice,
            BigDecimal discountAmount,
            BigDecimal taxAmount,
            BigDecimal lineTotal
    ) {
    }

    public record TaxInput(
            String taxSchemeCode,
            String taxTypeCode,
            BigDecimal taxRate,
            BigDecimal taxableAmount,
            BigDecimal taxAmount
    ) {
    }

    public record ActiveTaxRule(
            String taxSchemeCode,
            String taxTypeCode,
            BigDecimal taxRate,
            String ruleSetVersion
    ) {
    }

    public record FindingSpec(
            String ruleCode,
            ValidationSeverity severity,
            String message,
            Map<String, Object> expectedValue,
            Map<String, Object> actualValue
    ) {
    }
}
