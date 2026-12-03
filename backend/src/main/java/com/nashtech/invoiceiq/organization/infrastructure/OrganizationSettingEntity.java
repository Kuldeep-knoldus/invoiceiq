package com.nashtech.invoiceiq.organization.infrastructure;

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
@Table(name = "organization_setting")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class OrganizationSettingEntity {

    @Id
    private UUID id;

    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Column(name = "setting_key", nullable = false, length = 128)
    private String settingKey;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "setting_value_json", nullable = false, columnDefinition = "jsonb")
    private Map<String, Object> settingValueJson;

    @Column(name = "updated_by")
    private UUID updatedBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public OrganizationSettingEntity(
            UUID id,
            UUID organizationId,
            String settingKey,
            Map<String, Object> settingValueJson,
            UUID updatedBy,
            Instant now
    ) {
        this.id = id;
        this.organizationId = organizationId;
        this.settingKey = settingKey;
        this.settingValueJson = settingValueJson;
        this.updatedBy = updatedBy;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void updateValue(Map<String, Object> settingValueJson, UUID updatedBy, Instant now) {
        this.settingValueJson = settingValueJson;
        this.updatedBy = updatedBy;
        this.updatedAt = now;
    }
}
