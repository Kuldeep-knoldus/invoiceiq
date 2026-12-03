package com.nashtech.invoiceiq.purchaseorder.infrastructure;

import com.nashtech.invoiceiq.purchaseorder.domain.PurchaseOrderStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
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
@Table(name = "purchase_order")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PurchaseOrderEntity {

    @Id
    private UUID id;

    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Column(name = "vendor_id", nullable = false)
    private UUID vendorId;

    @Column(name = "po_number", nullable = false, length = 128)
    private String poNumber;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "currency_code", nullable = false, length = 3)
    private String currencyCode;

    @Column(name = "order_date", nullable = false)
    private LocalDate orderDate;

    @Column(name = "valid_until")
    private LocalDate validUntil;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private PurchaseOrderStatus status;

    @Column(name = "total_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal totalAmount;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public PurchaseOrderEntity(
            UUID id,
            UUID organizationId,
            UUID vendorId,
            String poNumber,
            String currencyCode,
            LocalDate orderDate,
            LocalDate validUntil,
            PurchaseOrderStatus status,
            BigDecimal totalAmount,
            Instant now
    ) {
        this.id = id;
        this.organizationId = organizationId;
        this.vendorId = vendorId;
        this.poNumber = poNumber;
        this.currencyCode = currencyCode;
        this.orderDate = orderDate;
        this.validUntil = validUntil;
        this.status = status;
        this.totalAmount = totalAmount;
        this.createdAt = now;
        this.updatedAt = now;
    }
}
