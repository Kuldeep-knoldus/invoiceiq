package com.nashtech.invoiceiq.validation.infrastructure;

import com.nashtech.invoiceiq.validation.domain.ValidationRunStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "validation_run")
public class ValidationRunEntity {

    @Id
    private UUID id;

    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Column(name = "invoice_id", nullable = false)
    private UUID invoiceId;

    @Column(name = "rule_set_version", nullable = false, length = 64)
    private String ruleSetVersion;

    @Enumerated(EnumType.STRING)
    @Column(name = "run_status", nullable = false, length = 32)
    private ValidationRunStatus runStatus;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "completed_at", nullable = false)
    private Instant completedAt;

    protected ValidationRunEntity() {
    }

    public ValidationRunEntity(
            UUID id,
            UUID organizationId,
            UUID invoiceId,
            String ruleSetVersion,
            ValidationRunStatus runStatus,
            Instant startedAt,
            Instant completedAt
    ) {
        this.id = id;
        this.organizationId = organizationId;
        this.invoiceId = invoiceId;
        this.ruleSetVersion = ruleSetVersion;
        this.runStatus = runStatus;
        this.startedAt = startedAt;
        this.completedAt = completedAt;
    }
}
