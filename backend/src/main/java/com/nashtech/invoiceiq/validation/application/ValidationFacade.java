package com.nashtech.invoiceiq.validation.application;

import com.nashtech.invoiceiq.validation.domain.ValidationRuleEngine;
import com.nashtech.invoiceiq.validation.domain.ValidationRunStatus;

import java.util.UUID;

public interface ValidationFacade {

    ValidationSummary validateAndPersist(
            UUID organizationId,
            UUID invoiceId,
            ValidationRuleEngine.InvoiceValidationInput input
    );

    record ValidationSummary(
            UUID validationRunId,
            ValidationRunStatus runStatus,
            int errorCount,
            int warningCount
    ) {
        public boolean hasFindings() {
            return errorCount > 0 || warningCount > 0;
        }
    }
}
