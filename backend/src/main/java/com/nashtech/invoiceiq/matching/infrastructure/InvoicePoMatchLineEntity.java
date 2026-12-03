package com.nashtech.invoiceiq.matching.infrastructure;

import com.nashtech.invoiceiq.matching.domain.MatchStatus;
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

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "invoice_po_match_line")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class InvoicePoMatchLineEntity {

    @Id
    private UUID id;

    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Column(name = "invoice_po_match_id", nullable = false)
    private UUID invoicePoMatchId;

    @Column(name = "invoice_line_item_id")
    private UUID invoiceLineItemId;

    @Column(name = "purchase_order_line_id")
    private UUID purchaseOrderLineId;

    @Column(name = "matched_quantity", nullable = false, precision = 19, scale = 6)
    private BigDecimal matchedQuantity;

    @Column(name = "matched_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal matchedAmount;

    @Column(name = "variance_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal varianceAmount;

    @Enumerated(EnumType.STRING)
    @Column(name = "match_status", nullable = false, length = 32)
    private MatchStatus matchStatus;

    @Column(name = "explanation_code", nullable = false, length = 64)
    private String explanationCode;
}
