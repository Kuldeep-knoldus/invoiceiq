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
            List<PurchaseOrderLineView> lines,
            UUID generatedInvoiceId,
            String generatedInvoiceNumber
    ) {
        public PurchaseOrderView(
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
            this(id, organizationId, vendorId, poNumber, currencyCode, orderDate, validUntil, status, totalAmount, lines, null, null);
        }

        public PurchaseOrderView withGeneratedInvoice(UUID invoiceId, String invoiceNumber) {
            return new PurchaseOrderView(
                    id, organizationId, vendorId, poNumber, currencyCode, orderDate, validUntil,
                    status, totalAmount, lines, invoiceId, invoiceNumber
            );
        }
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
