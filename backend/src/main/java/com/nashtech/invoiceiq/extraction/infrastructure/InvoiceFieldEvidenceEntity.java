package com.nashtech.invoiceiq.extraction.infrastructure;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.UUID;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Entity
@Table(name = "invoice_field_evidence")
public class InvoiceFieldEvidenceEntity {

    @Id
    private UUID id;

    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Column(name = "invoice_extraction_id", nullable = false)
    private UUID invoiceExtractionId;

    @Column(name = "field_path", nullable = false, length = 255)
    private String fieldPath;

    @Column(name = "page_number")
    private Integer pageNumber;

    @Column(name = "evidence_text", columnDefinition = "text")
    private String evidenceText;

    @Column(name = "confidence_value", precision = 5, scale = 4)
    private BigDecimal confidenceValue;

    @Column(name = "confidence_source", length = 64)
    private String confidenceSource;
}
