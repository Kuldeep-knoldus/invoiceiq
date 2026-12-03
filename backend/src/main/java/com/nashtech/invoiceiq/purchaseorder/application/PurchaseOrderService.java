package com.nashtech.invoiceiq.purchaseorder.application;

import com.nashtech.invoiceiq.audit.application.AuditFacade;
import com.nashtech.invoiceiq.audit.application.RecordAuditEventCommand;
import com.nashtech.invoiceiq.audit.domain.ActorType;
import com.nashtech.invoiceiq.common.application.ConflictException;
import com.nashtech.invoiceiq.common.application.ResourceNotFoundException;
import com.nashtech.invoiceiq.common.application.TenantContext;
import com.nashtech.invoiceiq.common.domain.AuthenticatedPrincipal;
import com.nashtech.invoiceiq.purchaseorder.api.CreatePurchaseOrderRequest;
import com.nashtech.invoiceiq.purchaseorder.domain.PurchaseOrderStatus;
import com.nashtech.invoiceiq.purchaseorder.infrastructure.PurchaseOrderEntity;
import com.nashtech.invoiceiq.purchaseorder.infrastructure.PurchaseOrderJpaRepository;
import com.nashtech.invoiceiq.purchaseorder.infrastructure.PurchaseOrderLineEntity;
import com.nashtech.invoiceiq.purchaseorder.infrastructure.PurchaseOrderLineJpaRepository;
import com.nashtech.invoiceiq.vendor.application.VendorFacade;
import com.nashtech.invoiceiq.vendor.application.VendorInfo;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PurchaseOrderService implements PurchaseOrderFacade {

    private final PurchaseOrderJpaRepository poRepository;
    private final PurchaseOrderLineJpaRepository poLineRepository;
    private final VendorFacade vendorFacade;
    private final AuditFacade auditFacade;

    @Transactional
    public PurchaseOrderView createPurchaseOrder(CreatePurchaseOrderRequest request) {
        AuthenticatedPrincipal principal = TenantContext.requirePrincipal();
        UUID organizationId = principal.organizationId();

        VendorInfo vendor = vendorFacade.requireActiveVendor(organizationId, request.vendorId());
        String poNumber = request.poNumber().trim().toUpperCase(Locale.ROOT);
        if (poRepository.existsByOrganizationIdAndPoNumber(organizationId, poNumber)) {
            throw new ConflictException("Purchase order number already exists: " + poNumber);
        }

        String currencyCode = request.currencyCode() != null && !request.currencyCode().isBlank()
                ? request.currencyCode().trim().toUpperCase(Locale.ROOT)
                : vendor.defaultCurrencyCode();

        UUID poId = UUID.randomUUID();
        Instant now = Instant.now();

        List<PurchaseOrderLineEntity> lineEntities = new ArrayList<>();
        BigDecimal totalAmount = BigDecimal.ZERO;
        int lineNum = 1;
        for (CreatePurchaseOrderRequest.LineRequest line : request.lines()) {
            BigDecimal lineTotal = line.orderedQuantity()
                    .multiply(line.unitPrice())
                    .setScale(4, RoundingMode.HALF_UP);
            totalAmount = totalAmount.add(lineTotal);
            lineEntities.add(new PurchaseOrderLineEntity(
                    UUID.randomUUID(),
                    organizationId,
                    poId,
                    lineNum++,
                    line.description().trim(),
                    line.itemCode() != null ? line.itemCode().trim() : null,
                    line.orderedQuantity(),
                    line.unitPrice(),
                    lineTotal,
                    line.quantityTolerance() != null ? line.quantityTolerance() : BigDecimal.ZERO,
                    line.priceTolerance() != null ? line.priceTolerance() : BigDecimal.ZERO
            ));
        }

        PurchaseOrderEntity savedPo = poRepository.save(new PurchaseOrderEntity(
                poId,
                organizationId,
                vendor.id(),
                poNumber,
                currencyCode,
                request.orderDate(),
                request.validUntil(),
                PurchaseOrderStatus.OPEN,
                totalAmount.setScale(4, RoundingMode.HALF_UP),
                now
        ));
        List<PurchaseOrderLineEntity> savedLines = poLineRepository.saveAll(lineEntities);

        auditFacade.recordEvent(new RecordAuditEventCommand(
                organizationId,
                ActorType.USER,
                principal.userId(),
                "PURCHASE_ORDER_CREATED",
                "PURCHASE_ORDER",
                poId,
                null,
                null,
                Map.of("poNumber", poNumber, "totalAmount", savedPo.getTotalAmount().toString())
        ));

        return toView(savedPo, savedLines);
    }

    @Transactional(readOnly = true)
    public Page<PurchaseOrderView> listPurchaseOrders(Pageable pageable) {
        UUID organizationId = TenantContext.requireOrganizationId();
        return poRepository.findAllByOrganizationId(organizationId, pageable)
                .map(po -> toView(po, List.of()));
    }

    @Override
    @Transactional(readOnly = true)
    public PurchaseOrderView getPurchaseOrder(UUID organizationId, UUID purchaseOrderId) {
        PurchaseOrderEntity po = poRepository.findByIdAndOrganizationId(purchaseOrderId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Purchase order not found"));
        List<PurchaseOrderLineEntity> lines = poLineRepository
                .findAllByOrganizationIdAndPurchaseOrderIdOrderByLineNumberAsc(organizationId, purchaseOrderId);
        return toView(po, lines);
    }

    private static PurchaseOrderView toView(PurchaseOrderEntity po, List<PurchaseOrderLineEntity> lines) {
        List<PurchaseOrderLineView> lineViews = lines.stream()
                .map(l -> new PurchaseOrderLineView(
                        l.getId(),
                        l.getLineNumber(),
                        l.getDescription(),
                        l.getItemCode(),
                        l.getOrderedQuantity(),
                        l.getUnitPrice(),
                        l.getLineTotal(),
                        l.getQuantityTolerance(),
                        l.getPriceTolerance()
                ))
                .toList();
        return new PurchaseOrderView(
                po.getId(),
                po.getOrganizationId(),
                po.getVendorId(),
                po.getPoNumber(),
                po.getCurrencyCode(),
                po.getOrderDate(),
                po.getValidUntil(),
                po.getStatus(),
                po.getTotalAmount(),
                lineViews
        );
    }
}
