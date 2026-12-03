package com.nashtech.invoiceiq.invoice.infrastructure;

import com.nashtech.invoiceiq.invoice.domain.InvoiceStateMachine;
import com.nashtech.invoiceiq.invoice.domain.InvoiceStatus;
import com.nashtech.invoiceiq.invoice.domain.SourceType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "invoice")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class InvoiceEntity {

    @Id
    private UUID id;

    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Column(name = "vendor_id")
    private UUID vendorId;

    @Column(name = "document_id", nullable = false)
    private UUID documentId;

    @Column(name = "invoice_number", length = 128)
    private String invoiceNumber;

    @Column(name = "normalized_invoice_number", length = 128)
    private String normalizedInvoiceNumber;

    @Column(name = "invoice_date")
    private LocalDate invoiceDate;

    @Column(name = "due_date")
    private LocalDate dueDate;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "currency_code", nullable = false, length = 3)
    private String currencyCode;

    @Column(name = "subtotal_amount", precision = 19, scale = 4)
    private BigDecimal subtotalAmount;

    @Column(name = "discount_amount", precision = 19, scale = 4)
    private BigDecimal discountAmount;

    @Column(name = "tax_amount", precision = 19, scale = 4)
    private BigDecimal taxAmount;

    @Column(name = "total_amount", precision = 19, scale = 4)
    private BigDecimal totalAmount;

    @Column(name = "amount_due", precision = 19, scale = 4)
    private BigDecimal amountDue;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private InvoiceStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_type", nullable = false, length = 32)
    private SourceType sourceType;

    @Column(name = "uploaded_by", nullable = false)
    private UUID uploadedBy;

    @Version
    @Column(nullable = false)
    private int version;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public InvoiceEntity(
            UUID id,
            UUID organizationId,
            UUID vendorId,
            UUID documentId,
            String currencyCode,
            SourceType sourceType,
            UUID uploadedBy,
            Instant now
    ) {
        this.id = id;
        this.organizationId = organizationId;
        this.vendorId = vendorId;
        this.documentId = documentId;
        this.currencyCode = currencyCode;
        this.status = InvoiceStatus.UPLOADED;
        this.sourceType = sourceType;
        this.uploadedBy = uploadedBy;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void transitionTo(InvoiceStatus targetStatus, Instant now) {
        InvoiceStateMachine.assertCanTransition(this.status, targetStatus);
        this.status = targetStatus;
        this.updatedAt = now;
    }

    public void applyExtractedHeader(
            String invoiceNumber,
            String normalizedInvoiceNumber,
            LocalDate invoiceDate,
            LocalDate dueDate,
            String currencyCode,
            BigDecimal subtotalAmount,
            BigDecimal discountAmount,
            BigDecimal taxAmount,
            BigDecimal totalAmount,
            Instant now
    ) {
        this.invoiceNumber = invoiceNumber;
        this.normalizedInvoiceNumber = normalizedInvoiceNumber;
        this.invoiceDate = invoiceDate;
        this.dueDate = dueDate;
        if (currencyCode != null && !currencyCode.isBlank()) {
            this.currencyCode = currencyCode;
        }
        this.subtotalAmount = subtotalAmount;
        this.discountAmount = discountAmount;
        this.taxAmount = taxAmount;
        this.totalAmount = totalAmount;
        this.amountDue = totalAmount;
        this.updatedAt = now;
    }
}
