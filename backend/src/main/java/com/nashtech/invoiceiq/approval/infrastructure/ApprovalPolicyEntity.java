package com.nashtech.invoiceiq.approval.infrastructure;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "approval_policy")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ApprovalPolicyEntity {

    @Id
    private UUID id;

    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Column(nullable = false, length = 255)
    private String name;

    @Column(name = "policy_version", nullable = false)
    private int policyVersion;

    @Column(name = "is_active", nullable = false)
    private boolean isActive;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "configuration_json", nullable = false, columnDefinition = "jsonb")
    private Map<String, Object> configurationJson;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public ApprovalPolicyEntity(
            UUID id,
            UUID organizationId,
            String name,
            int policyVersion,
            boolean isActive,
            Map<String, Object> configurationJson,
            Instant now
    ) {
        this.id = id;
        this.organizationId = organizationId;
        this.name = name;
        this.policyVersion = policyVersion;
        this.isActive = isActive;
        this.configurationJson = configurationJson;
        this.createdAt = now;
        this.updatedAt = now;
    }
}
