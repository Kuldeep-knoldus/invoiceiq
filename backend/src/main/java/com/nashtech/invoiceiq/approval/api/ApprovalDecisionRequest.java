package com.nashtech.invoiceiq.approval.api;

import com.nashtech.invoiceiq.approval.domain.ApprovalDecisionType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ApprovalDecisionRequest(
        @NotNull ApprovalDecisionType decision,
        @Size(max = 1024) String reason,
        boolean forceOverride
) {
    public ApprovalDecisionRequest(ApprovalDecisionType decision, String reason) {
        this(decision, reason, false);
    }
}
