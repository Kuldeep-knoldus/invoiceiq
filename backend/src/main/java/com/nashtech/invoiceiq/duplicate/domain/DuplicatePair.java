package com.nashtech.invoiceiq.duplicate.domain;

import java.util.UUID;

/**
 * Canonicalized duplicate invoice pair ensuring {@code firstInvoiceId < secondInvoiceId}
 * so the same pair is never persisted twice in reversed order.
 */
public record DuplicatePair(UUID firstInvoiceId, UUID secondInvoiceId) {

    public DuplicatePair {
        if (firstInvoiceId.equals(secondInvoiceId)) {
            throw new IllegalArgumentException("An invoice cannot be a duplicate of itself");
        }
        if (compareUnsigned(firstInvoiceId, secondInvoiceId) > 0) {
            UUID tmp = firstInvoiceId;
            firstInvoiceId = secondInvoiceId;
            secondInvoiceId = tmp;
        }
    }

    private static int compareUnsigned(UUID a, UUID b) {
        int msb = Long.compareUnsigned(a.getMostSignificantBits(), b.getMostSignificantBits());
        return msb != 0 ? msb : Long.compareUnsigned(a.getLeastSignificantBits(), b.getLeastSignificantBits());
    }
}
