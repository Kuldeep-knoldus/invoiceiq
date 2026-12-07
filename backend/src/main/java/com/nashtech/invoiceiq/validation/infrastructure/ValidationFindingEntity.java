package com.nashtech.invoiceiq.validation.infrastructure;

import com.nashtech.invoiceiq.validation.domain.FindingStatus;
import com.nashtech.invoiceiq.validation.domain.ValidationSeverity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.Map;
import java.util.UUID;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Entity
@Table(name = "validation_finding")
public class ValidationFindingEntity {

    @Id
    private UUID id;

    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Column(name = "validation_run_id", nullable = false)
    private UUID validationRunId;

    @Column(name = "rule_code", nullable = false, length = 64)
    private String ruleCode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private ValidationSeverity severity;

    @Enumerated(EnumType.STRING)
    @Column(name = "finding_status", nullable = false, length = 32)
    private FindingStatus findingStatus;

    @Column(nullable = false, length = 512)
    private String message;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "expected_value_json", columnDefinition = "jsonb")
    private Map<String, Object> expectedValueJson;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "actual_value_json", columnDefinition = "jsonb")
    private Map<String, Object> actualValueJson;
}
