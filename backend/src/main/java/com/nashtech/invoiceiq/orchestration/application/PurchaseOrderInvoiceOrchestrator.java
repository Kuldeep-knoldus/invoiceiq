package com.nashtech.invoiceiq.orchestration.application;

import com.nashtech.invoiceiq.common.application.TenantContext;
import com.nashtech.invoiceiq.common.domain.AuthenticatedPrincipal;
import com.nashtech.invoiceiq.invoice.application.InvoiceFacade;
import com.nashtech.invoiceiq.invoice.application.InvoiceSummaryView;
import com.nashtech.invoiceiq.matching.application.MatchingFacade;
import com.nashtech.invoiceiq.notification.application.NotificationService;
import com.nashtech.invoiceiq.purchaseorder.application.PurchaseOrderFacade;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;

/**
 * Generates a NEEDS_REVIEW PDF invoice + line items whenever a purchase order is placed,
 * auto-matches it against the PO, and notifies the creator.
 */
@Service
@RequiredArgsConstructor
public class PurchaseOrderInvoiceOrchestrator {

    private final InvoiceFacade invoiceFacade;
    private final MatchingFacade matchingFacade;
    private final NotificationService notificationService;

    public PurchaseOrderFacade.PurchaseOrderView generateInvoiceForOrder(PurchaseOrderFacade.PurchaseOrderView po) {
        AuthenticatedPrincipal principal = TenantContext.requirePrincipal();

        List<InvoiceFacade.LineItemData> invoiceLines = po.lines() != null
                ? po.lines().stream()
                        .map(line -> new InvoiceFacade.LineItemData(
                                line.lineNumber(),
                                line.description(),
                                line.itemCode(),
                                line.orderedQuantity(),
                                null,
                                line.unitPrice(),
                                BigDecimal.ZERO,
                                BigDecimal.ZERO,
                                line.lineTotal()
                        ))
                        .toList()
                : List.of();

        InvoiceSummaryView generated = invoiceFacade.createInvoiceFromPurchaseOrder(
                new InvoiceFacade.CreateInvoiceFromPoCommand(
                        po.vendorId(),
                        po.poNumber(),
                        po.currencyCode(),
                        po.orderDate(),
                        po.validUntil(),
                        po.totalAmount(),
                        invoiceLines
                )
        );

        matchingFacade.matchInvoiceToPo(generated.id(), po.id());

        notificationService.sendNotification(
                principal.organizationId(),
                principal.userId(),
                "INVOICE_NEEDS_REVIEW",
                "Invoice Generated from PO",
                "Invoice " + generated.invoiceNumber() + " was generated from PO "
                        + po.poNumber() + " and is pending review."
        );

        return po.withGeneratedInvoice(generated.id(), generated.invoiceNumber());
    }
}
