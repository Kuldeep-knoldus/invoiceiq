package com.nashtech.invoiceiq.unit;

import com.nashtech.invoiceiq.validation.domain.ValidationRuleEngine;
import com.nashtech.invoiceiq.validation.domain.ValidationSeverity;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ValidationRuleEngineTests {

    private static final List<ValidationRuleEngine.ActiveTaxRule> DEMO_RULES = List.of(
            new ValidationRuleEngine.ActiveTaxRule("IN_GST", "IGST", new BigDecimal("0.180000"), "IN_GST_DEMO_V1"),
            new ValidationRuleEngine.ActiveTaxRule("IN_GST", "CGST", new BigDecimal("0.090000"), "IN_GST_DEMO_V1"),
            new ValidationRuleEngine.ActiveTaxRule("IN_GST", "SGST", new BigDecimal("0.090000"), "IN_GST_DEMO_V1")
    );

    @Test
    void passesValidIndianGstInvoice() {
        var input = new ValidationRuleEngine.InvoiceValidationInput(
                "IN",
                "27AAPFU0939F1ZV",
                "INV-2026-001",
                LocalDate.of(2026, 11, 1),
                LocalDate.of(2026, 11, 30),
                "INR",
                new BigDecimal("1000.00"),
                BigDecimal.ZERO,
                new BigDecimal("180.00"),
                new BigDecimal("1180.00"),
                List.of(new ValidationRuleEngine.LineItemInput(
                        1,
                        new BigDecimal("2"),
                        new BigDecimal("500.00"),
                        BigDecimal.ZERO,
                        new BigDecimal("180.00"),
                        new BigDecimal("1180.00")
                )),
                List.of(new ValidationRuleEngine.TaxInput(
                        "IN_GST",
                        "IGST",
                        new BigDecimal("0.180000"),
                        new BigDecimal("1000.00"),
                        new BigDecimal("180.00")
                ))
        );

        List<ValidationRuleEngine.FindingSpec> findings = ValidationRuleEngine.evaluate(input, DEMO_RULES);
        assertThat(findings).isEmpty();
    }

    @Test
    void flagsArithmeticDateGstinAndTaxErrors() {
        var input = new ValidationRuleEngine.InvoiceValidationInput(
                "IN",
                "INVALID-GSTIN",
                "INV-ERR-1",
                LocalDate.of(2026, 11, 15),
                LocalDate.of(2026, 11, 1),
                "INR",
                new BigDecimal("1000.00"),
                BigDecimal.ZERO,
                new BigDecimal("180.00"),
                new BigDecimal("999.00"),
                List.of(new ValidationRuleEngine.LineItemInput(
                        1,
                        new BigDecimal("2"),
                        new BigDecimal("500.00"),
                        BigDecimal.ZERO,
                        new BigDecimal("180.00"),
                        new BigDecimal("1000.00")
                )),
                List.of(new ValidationRuleEngine.TaxInput(
                        "IN_GST",
                        "IGST",
                        new BigDecimal("0.180000"),
                        new BigDecimal("1000.00"),
                        new BigDecimal("100.00")
                ))
        );

        List<ValidationRuleEngine.FindingSpec> findings = ValidationRuleEngine.evaluate(input, DEMO_RULES);
        assertThat(findings)
                .extracting(ValidationRuleEngine.FindingSpec::ruleCode)
                .containsExactlyInAnyOrder(
                        "DATE_ORDERING",
                        "IN_GST_TAX_ID_FORMAT",
                        "LINE_ITEM_ARITHMETIC",
                        "HEADER_TOTAL_RECONCILIATION",
                        "TAX_CALCULATION_MISMATCH"
                );
        assertThat(findings).allMatch(f -> f.severity() == ValidationSeverity.ERROR);
    }
}
