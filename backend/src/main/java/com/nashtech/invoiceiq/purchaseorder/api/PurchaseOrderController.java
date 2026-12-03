package com.nashtech.invoiceiq.purchaseorder.api;

import com.nashtech.invoiceiq.common.application.TenantContext;
import com.nashtech.invoiceiq.purchaseorder.application.PurchaseOrderFacade;
import com.nashtech.invoiceiq.purchaseorder.application.PurchaseOrderService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/purchase-orders")
public class PurchaseOrderController {

    private final PurchaseOrderService purchaseOrderService;

    public PurchaseOrderController(PurchaseOrderService purchaseOrderService) {
        this.purchaseOrderService = purchaseOrderService;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'USER')")
    public ResponseEntity<PurchaseOrderFacade.PurchaseOrderView> createPurchaseOrder(
            @Valid @RequestBody CreatePurchaseOrderRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(purchaseOrderService.createPurchaseOrder(request));
    }

    @GetMapping
    public Page<PurchaseOrderFacade.PurchaseOrderView> listPurchaseOrders(
            @PageableDefault(size = 20, sort = "orderDate") Pageable pageable
    ) {
        return purchaseOrderService.listPurchaseOrders(pageable);
    }

    @GetMapping("/{purchaseOrderId}")
    public PurchaseOrderFacade.PurchaseOrderView getPurchaseOrder(@PathVariable UUID purchaseOrderId) {
        return purchaseOrderService.getPurchaseOrder(TenantContext.requireOrganizationId(), purchaseOrderId);
    }
}
