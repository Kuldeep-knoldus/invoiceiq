package com.nashtech.invoiceiq.matching.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Pure deterministic invoice-to-purchase-order matching engine.
 */
public final class PoMatchingEngine {

    public static final String RULE_VERSION = "PO_MATCH_V1";

    private PoMatchingEngine() {
    }

    public static MatchEvaluation evaluate(
            UUID invoiceVendorId,
            String invoiceCurrency,
            BigDecimal invoiceTotal,
            List<InvoiceLineInput> invoiceLines,
            UUID poVendorId,
            String poCurrency,
            List<PoLineInput> poLines
    ) {
        if (invoiceVendorId != null && !invoiceVendorId.equals(poVendorId)) {
            return new MatchEvaluation(
                    MatchStatus.OUT_OF_TOLERANCE,
                    BigDecimal.ZERO,
                    invoiceTotal != null ? invoiceTotal : BigDecimal.ZERO,
                    List.of(new LineEvaluation(null, null, BigDecimal.ZERO, BigDecimal.ZERO,
                            invoiceTotal != null ? invoiceTotal : BigDecimal.ZERO,
                            MatchStatus.OUT_OF_TOLERANCE, "VENDOR_MISMATCH"))
            );
        }
        if (invoiceCurrency != null && !invoiceCurrency.equalsIgnoreCase(poCurrency)) {
            return new MatchEvaluation(
                    MatchStatus.OUT_OF_TOLERANCE,
                    BigDecimal.ZERO,
                    invoiceTotal != null ? invoiceTotal : BigDecimal.ZERO,
                    List.of(new LineEvaluation(null, null, BigDecimal.ZERO, BigDecimal.ZERO,
                            invoiceTotal != null ? invoiceTotal : BigDecimal.ZERO,
                            MatchStatus.OUT_OF_TOLERANCE, "CURRENCY_MISMATCH"))
            );
        }

        if (invoiceLines == null || invoiceLines.isEmpty()) {
            return new MatchEvaluation(
                    MatchStatus.UNMATCHED,
                    BigDecimal.ZERO,
                    invoiceTotal != null ? invoiceTotal : BigDecimal.ZERO,
                    List.of()
            );
        }

        List<LineEvaluation> lineResults = new ArrayList<>();
        Set<UUID> usedPoLineIds = new HashSet<>();
        BigDecimal matchedAmount = BigDecimal.ZERO;
        BigDecimal unmatchedAmount = BigDecimal.ZERO;
        boolean anyOutOfTolerance = false;
        boolean anyPartial = false;
        boolean anyUnmatched = false;

        for (InvoiceLineInput invLine : invoiceLines) {
            Optional<PoLineInput> candidate = findMatchingPoLine(invLine, poLines, usedPoLineIds);
            if (candidate.isEmpty()) {
                anyUnmatched = true;
                BigDecimal lineAmt = invLine.lineTotal() != null ? invLine.lineTotal() : BigDecimal.ZERO;
                unmatchedAmount = unmatchedAmount.add(lineAmt);
                lineResults.add(new LineEvaluation(
                        invLine.id(), null, BigDecimal.ZERO, BigDecimal.ZERO, lineAmt,
                        MatchStatus.UNMATCHED, "NO_MATCHING_PO_LINE"
                ));
                continue;
            }

            PoLineInput poLine = candidate.get();
            usedPoLineIds.add(poLine.id());

            BigDecimal maxAllowedQty = poLine.orderedQuantity()
                    .multiply(BigDecimal.ONE.add(poLine.quantityTolerance()));
            BigDecimal priceDeltaAllowed = poLine.unitPrice().multiply(poLine.priceTolerance());
            BigDecimal minAllowedPrice = poLine.unitPrice().subtract(priceDeltaAllowed);
            BigDecimal maxAllowedPrice = poLine.unitPrice().add(priceDeltaAllowed);

            boolean qtyExceeds = invLine.quantity().compareTo(maxAllowedQty) > 0;
            boolean priceOutOfRange = invLine.unitPrice().compareTo(minAllowedPrice) < 0
                    || invLine.unitPrice().compareTo(maxAllowedPrice) > 0;

            BigDecimal expectedAtPoPrice = invLine.quantity().multiply(poLine.unitPrice()).setScale(4, RoundingMode.HALF_UP);
            BigDecimal actualLineNet = invLine.quantity().multiply(invLine.unitPrice()).setScale(4, RoundingMode.HALF_UP);
            BigDecimal variance = actualLineNet.subtract(expectedAtPoPrice);

            if (qtyExceeds || priceOutOfRange) {
                anyOutOfTolerance = true;
                String code = qtyExceeds ? "QUANTITY_EXCEEDS_TOLERANCE" : "PRICE_OUT_OF_TOLERANCE";
                unmatchedAmount = unmatchedAmount.add(actualLineNet);
                lineResults.add(new LineEvaluation(
                        invLine.id(), poLine.id(), invLine.quantity(), BigDecimal.ZERO, variance,
                        MatchStatus.OUT_OF_TOLERANCE, code
                ));
            } else if (invLine.quantity().compareTo(poLine.orderedQuantity()) < 0) {
                anyPartial = true;
                matchedAmount = matchedAmount.add(actualLineNet);
                lineResults.add(new LineEvaluation(
                        invLine.id(), poLine.id(), invLine.quantity(), actualLineNet, variance,
                        MatchStatus.PARTIALLY_MATCHED, "PARTIAL_QUANTITY_MATCH"
                ));
            } else {
                matchedAmount = matchedAmount.add(actualLineNet);
                lineResults.add(new LineEvaluation(
                        invLine.id(), poLine.id(), invLine.quantity(), actualLineNet, variance,
                        MatchStatus.MATCHED, "EXACT_MATCH"
                ));
            }
        }

        MatchStatus overall;
        if (anyOutOfTolerance) {
            overall = MatchStatus.OUT_OF_TOLERANCE;
        } else if (matchedAmount.signum() == 0) {
            overall = MatchStatus.UNMATCHED;
        } else if (anyPartial || anyUnmatched || usedPoLineIds.size() < poLines.size()) {
            overall = MatchStatus.PARTIALLY_MATCHED;
        } else {
            overall = MatchStatus.MATCHED;
        }

        return new MatchEvaluation(
                overall,
                matchedAmount.setScale(4, RoundingMode.HALF_UP),
                unmatchedAmount.setScale(4, RoundingMode.HALF_UP),
                List.copyOf(lineResults)
        );
    }

    private static Optional<PoLineInput> findMatchingPoLine(
            InvoiceLineInput invLine,
            List<PoLineInput> poLines,
            Set<UUID> usedPoLineIds
    ) {
        if (invLine.vendorItemCode() != null && !invLine.vendorItemCode().isBlank()) {
            Optional<PoLineInput> byCode = poLines.stream()
                    .filter(p -> !usedPoLineIds.contains(p.id()))
                    .filter(p -> p.itemCode() != null && p.itemCode().equalsIgnoreCase(invLine.vendorItemCode().trim()))
                    .findFirst();
            if (byCode.isPresent()) {
                return byCode;
            }
        }
        return poLines.stream()
                .filter(p -> !usedPoLineIds.contains(p.id()))
                .filter(p -> p.lineNumber() == invLine.lineNumber())
                .findFirst();
    }

    public record InvoiceLineInput(
            UUID id,
            int lineNumber,
            String vendorItemCode,
            BigDecimal quantity,
            BigDecimal unitPrice,
            BigDecimal lineTotal
    ) {
    }

    public record PoLineInput(
            UUID id,
            int lineNumber,
            String itemCode,
            BigDecimal orderedQuantity,
            BigDecimal unitPrice,
            BigDecimal quantityTolerance,
            BigDecimal priceTolerance
    ) {
    }

    public record LineEvaluation(
            UUID invoiceLineItemId,
            UUID purchaseOrderLineId,
            BigDecimal matchedQuantity,
            BigDecimal matchedAmount,
            BigDecimal varianceAmount,
            MatchStatus matchStatus,
            String explanationCode
    ) {
    }

    public record MatchEvaluation(
            MatchStatus matchStatus,
            BigDecimal matchedAmount,
            BigDecimal unmatchedAmount,
            List<LineEvaluation> lines
    ) {
    }
}
