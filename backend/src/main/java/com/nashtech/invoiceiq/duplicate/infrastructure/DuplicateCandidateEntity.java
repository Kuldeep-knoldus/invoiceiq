package com.nashtech.invoiceiq.duplicate.infrastructure;

import com.nashtech.invoiceiq.duplicate.domain.DuplicateReviewStatus;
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

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "duplicate_candidate")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class DuplicateCandidateEntity {

    @Id
    private UUID id;

    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Column(name = "invoice_id", nullable = false)
    private UUID invoiceId;

    @Column(name = "candidate_invoice_id", nullable = false)
    private UUID candidateInvoiceId;

    @Column(name = "detection_method", nullable = false, length = 64)
    private String detectionMethod;

    @Column(name = "similarity_score", precision = 5, scale = 4)
    private BigDecimal similarityScore;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "reason_json", nullable = false, columnDefinition = "jsonb")
    private Map<String, Object> reasonJson;

    @Enumerated(EnumType.STRING)
    @Column(name = "review_status", nullable = false, length = 32)
    private DuplicateReviewStatus reviewStatus;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
}
