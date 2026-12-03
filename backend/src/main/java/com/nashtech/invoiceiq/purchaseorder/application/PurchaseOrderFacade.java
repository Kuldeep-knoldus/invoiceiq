package com.nashtech.invoiceiq.purchaseorder.application;

import com.nashtech.invoiceiq.purchaseorder.domain.PurchaseOrderStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface PurchaseOrderFacade {

    PurchaseOrderView getPurchaseOrder(UUID organizationId, UUID purchaseOrderId);

    record PurchaseOrderView(
            UUID id,
            UUID organizationId,
            UUID vendorId,
            String poNumber,
            String currencyCode,
            LocalDate orderDate,
            LocalDate validUntil,
            PurchaseOrderStatus status,
            BigDecimal totalAmount,
            List<PurchaseOrderLineView> lines
    ) {
    }

    record PurchaseOrderLineView(
            UUID id,
            int lineNumber,
            String description,
            String itemCode,
            BigDecimal orderedQuantity,
            BigDecimal unitPrice,
            BigDecimal lineTotal,
            BigDecimal quantityTolerance,
            BigDecimal priceTolerance
    ) {
    }
}
