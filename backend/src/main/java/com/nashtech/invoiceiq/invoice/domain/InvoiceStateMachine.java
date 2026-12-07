package com.nashtech.invoiceiq.invoice.domain;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Deterministic invoice lifecycle state machine per PRD §8.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class InvoiceStateMachine {

    private static final Map<InvoiceStatus, Set<InvoiceStatus>> ALLOWED_TRANSITIONS = new EnumMap<>(InvoiceStatus.class);

    static {
        ALLOWED_TRANSITIONS.put(InvoiceStatus.UPLOADED, EnumSet.of(InvoiceStatus.QUEUED, InvoiceStatus.CANCELLED));
        ALLOWED_TRANSITIONS.put(InvoiceStatus.QUEUED, EnumSet.of(InvoiceStatus.PROCESSING, InvoiceStatus.CANCELLED));
        ALLOWED_TRANSITIONS.put(InvoiceStatus.PROCESSING, EnumSet.of(InvoiceStatus.EXTRACTED, InvoiceStatus.FAILED));
        ALLOWED_TRANSITIONS.put(InvoiceStatus.EXTRACTED, EnumSet.of(InvoiceStatus.VALIDATING));
        ALLOWED_TRANSITIONS.put(InvoiceStatus.VALIDATING, EnumSet.of(
                InvoiceStatus.NEEDS_REVIEW, InvoiceStatus.READY_FOR_APPROVAL, InvoiceStatus.FAILED));
        ALLOWED_TRANSITIONS.put(InvoiceStatus.NEEDS_REVIEW, EnumSet.of(InvoiceStatus.VALIDATING, InvoiceStatus.CANCELLED));
        ALLOWED_TRANSITIONS.put(InvoiceStatus.READY_FOR_APPROVAL, EnumSet.of(
                InvoiceStatus.PENDING_APPROVAL, InvoiceStatus.CANCELLED));
        ALLOWED_TRANSITIONS.put(InvoiceStatus.PENDING_APPROVAL, EnumSet.of(InvoiceStatus.APPROVED, InvoiceStatus.REJECTED));
        ALLOWED_TRANSITIONS.put(InvoiceStatus.FAILED, EnumSet.of(InvoiceStatus.QUEUED, InvoiceStatus.CANCELLED));
        ALLOWED_TRANSITIONS.put(InvoiceStatus.APPROVED, EnumSet.noneOf(InvoiceStatus.class));
        ALLOWED_TRANSITIONS.put(InvoiceStatus.REJECTED, EnumSet.noneOf(InvoiceStatus.class));
        ALLOWED_TRANSITIONS.put(InvoiceStatus.CANCELLED, EnumSet.noneOf(InvoiceStatus.class));
    }

    public static boolean canTransition(InvoiceStatus from, InvoiceStatus to) {
        return ALLOWED_TRANSITIONS.getOrDefault(from, Set.of()).contains(to);
    }

    public static void assertCanTransition(InvoiceStatus from, InvoiceStatus to) {
        if (!canTransition(from, to)) {
            throw new IllegalStateException("Illegal invoice state transition from " + from + " to " + to);
        }
    }
}
