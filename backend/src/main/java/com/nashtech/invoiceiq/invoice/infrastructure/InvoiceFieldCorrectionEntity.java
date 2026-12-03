package com.nashtech.invoiceiq.invoice.infrastructure;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "invoice_field_correction")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class InvoiceFieldCorrectionEntity {

    @Id
    private UUID id;

    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Column(name = "invoice_id", nullable = false)
    private UUID invoiceId;

    @Column(name = "field_path", nullable = false, length = 255)
    private String fieldPath;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "previous_value_json", columnDefinition = "jsonb")
    private Map<String, Object> previousValueJson;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "corrected_value_json", nullable = false, columnDefinition = "jsonb")
    private Map<String, Object> correctedValueJson;

    @Column(name = "corrected_by", nullable = false)
    private UUID correctedBy;

    @Column(name = "correction_reason", length = 512)
    private String correctionReason;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
}
