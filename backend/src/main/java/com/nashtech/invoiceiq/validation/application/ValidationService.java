package com.nashtech.invoiceiq.validation.application;

import com.nashtech.invoiceiq.validation.domain.FindingStatus;
import com.nashtech.invoiceiq.validation.domain.ValidationRuleEngine;
import com.nashtech.invoiceiq.validation.domain.ValidationRunStatus;
import com.nashtech.invoiceiq.validation.domain.ValidationSeverity;
import com.nashtech.invoiceiq.validation.infrastructure.TaxRuleEntity;
import com.nashtech.invoiceiq.validation.infrastructure.TaxRuleJpaRepository;
import com.nashtech.invoiceiq.validation.infrastructure.ValidationFindingEntity;
import com.nashtech.invoiceiq.validation.infrastructure.ValidationFindingJpaRepository;
import com.nashtech.invoiceiq.validation.infrastructure.ValidationRunEntity;
import com.nashtech.invoiceiq.validation.infrastructure.ValidationRunJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ValidationService implements ValidationFacade {

    private static final String DEFAULT_RULE_SET_VERSION = "IN_GST_DEMO_V1";

    private final TaxRuleJpaRepository taxRuleRepository;
    private final ValidationRunJpaRepository validationRunRepository;
    private final ValidationFindingJpaRepository validationFindingRepository;

    @Override
    @Transactional
    public ValidationSummary validateAndPersist(
            UUID organizationId,
            UUID invoiceId,
            ValidationRuleEngine.InvoiceValidationInput input
    ) {
        Instant startedAt = Instant.now();
        LocalDate effectiveDate = input.invoiceDate() != null ? input.invoiceDate() : LocalDate.now();
        String countryCode = input.countryCode() != null ? input.countryCode() : "IN";

        List<TaxRuleEntity> ruleEntities = taxRuleRepository.findActiveRulesForDate(countryCode, effectiveDate);
        List<ValidationRuleEngine.ActiveTaxRule> activeRules = ruleEntities.stream()
                .map(r -> new ValidationRuleEngine.ActiveTaxRule(
                        r.getTaxSchemeCode(),
                        r.getTaxTypeCode(),
                        r.getTaxRate(),
                        r.getRuleSetVersion()
                ))
                .toList();

        String ruleSetVersion = ruleEntities.isEmpty()
                ? DEFAULT_RULE_SET_VERSION
                : ruleEntities.getFirst().getRuleSetVersion();

        List<ValidationRuleEngine.FindingSpec> findings = ValidationRuleEngine.evaluate(input, activeRules);
        ValidationRunStatus runStatus = findings.isEmpty()
                ? ValidationRunStatus.PASSED
                : ValidationRunStatus.FAILED_WITH_FINDINGS;

        UUID runId = UUID.randomUUID();
        validationRunRepository.save(new ValidationRunEntity(
                runId,
                organizationId,
                invoiceId,
                ruleSetVersion,
                runStatus,
                startedAt,
                Instant.now()
        ));

        if (!findings.isEmpty()) {
            List<ValidationFindingEntity> findingEntities = findings.stream()
                    .map(f -> new ValidationFindingEntity(
                            UUID.randomUUID(),
                            organizationId,
                            runId,
                            f.ruleCode(),
                            f.severity(),
                            FindingStatus.OPEN,
                            f.message(),
                            f.expectedValue(),
                            f.actualValue()
                    ))
                    .toList();
            validationFindingRepository.saveAll(findingEntities);
        }

        int errors = (int) findings.stream().filter(f -> f.severity() == ValidationSeverity.ERROR).count();
        int warnings = (int) findings.stream().filter(f -> f.severity() == ValidationSeverity.WARNING).count();
        return new ValidationSummary(runId, runStatus, errors, warnings);
    }
}
