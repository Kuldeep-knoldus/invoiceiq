package com.nashtech.invoiceiq.matching.application;

import com.nashtech.invoiceiq.audit.application.AuditFacade;
import com.nashtech.invoiceiq.audit.application.RecordAuditEventCommand;
import com.nashtech.invoiceiq.audit.domain.ActorType;
import com.nashtech.invoiceiq.common.application.TenantContext;
import com.nashtech.invoiceiq.common.domain.AuthenticatedPrincipal;
import com.nashtech.invoiceiq.invoice.application.InvoiceFacade;
import com.nashtech.invoiceiq.matching.domain.MatchStatus;
import com.nashtech.invoiceiq.matching.domain.PoMatchingEngine;
import com.nashtech.invoiceiq.matching.infrastructure.InvoicePoMatchEntity;
import com.nashtech.invoiceiq.matching.infrastructure.InvoicePoMatchJpaRepository;
import com.nashtech.invoiceiq.matching.infrastructure.InvoicePoMatchLineEntity;
import com.nashtech.invoiceiq.matching.infrastructure.InvoicePoMatchLineJpaRepository;
import com.nashtech.invoiceiq.purchaseorder.application.PurchaseOrderFacade;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class MatchingService implements MatchingFacade {

    private final InvoiceFacade invoiceFacade;
    private final PurchaseOrderFacade purchaseOrderFacade;
    private final InvoicePoMatchJpaRepository matchRepository;
    private final InvoicePoMatchLineJpaRepository matchLineRepository;
    private final AuditFacade auditFacade;

    @Override
    @Transactional
    public MatchResultView matchInvoiceToPo(UUID invoiceId, UUID purchaseOrderId) {
        AuthenticatedPrincipal principal = TenantContext.requirePrincipal();
        UUID orgId = principal.organizationId();

        InvoiceFacade.InvoiceContextView invoice = invoiceFacade.getInvoiceContext(orgId, invoiceId);
        List<InvoiceFacade.InvoiceLineView> invoiceLines = invoiceFacade.getInvoiceLines(orgId, invoiceId);
        PurchaseOrderFacade.PurchaseOrderView po = purchaseOrderFacade.getPurchaseOrder(orgId, purchaseOrderId);

        PoMatchingEngine.MatchEvaluation evaluation = PoMatchingEngine.evaluate(
                invoice.vendorId(),
                invoice.currencyCode(),
                invoice.totalAmount(),
                invoiceLines.stream().map(l -> new PoMatchingEngine.InvoiceLineInput(
                        l.id(), l.lineNumber(), l.vendorItemCode(), l.quantity(), l.unitPrice(), l.lineTotal()))
                        .toList(),
                po.vendorId(),
                po.currencyCode(),
                po.lines().stream().map(p -> new PoMatchingEngine.PoLineInput(
                        p.id(), p.lineNumber(), p.itemCode(), p.orderedQuantity(),
                        p.unitPrice(), p.quantityTolerance(), p.priceTolerance()))
                        .toList()
        );

        UUID matchId = UUID.randomUUID();
        Instant now = Instant.now();
        matchRepository.save(new InvoicePoMatchEntity(
                matchId,
                orgId,
                invoiceId,
                purchaseOrderId,
                evaluation.matchStatus(),
                evaluation.matchedAmount(),
                evaluation.unmatchedAmount(),
                now,
                PoMatchingEngine.RULE_VERSION
        ));

        List<InvoicePoMatchLineEntity> lineEntities = evaluation.lines().stream()
                .map(le -> new InvoicePoMatchLineEntity(
                        UUID.randomUUID(),
                        orgId,
                        matchId,
                        le.invoiceLineItemId(),
                        le.purchaseOrderLineId(),
                        le.matchedQuantity(),
                        le.matchedAmount(),
                        le.varianceAmount(),
                        le.matchStatus(),
                        le.explanationCode()
                ))
                .toList();
        matchLineRepository.saveAll(lineEntities);

        auditFacade.recordEvent(new RecordAuditEventCommand(
                orgId,
                ActorType.USER,
                principal.userId(),
                "INVOICE_PO_MATCHED",
                "INVOICE",
                invoiceId,
                null,
                null,
                Map.of("purchaseOrderId", purchaseOrderId.toString(), "matchStatus", evaluation.matchStatus().name())
        ));

        return new MatchResultView(
                matchId,
                invoiceId,
                purchaseOrderId,
                evaluation.matchStatus(),
                evaluation.matchedAmount(),
                evaluation.unmatchedAmount(),
                evaluation.lines()
        );
    }

    public record MatchResultView(
            UUID matchId,
            UUID invoiceId,
            UUID purchaseOrderId,
            MatchStatus matchStatus,
            BigDecimal matchedAmount,
            BigDecimal unmatchedAmount,
            List<PoMatchingEngine.LineEvaluation> lines
    ) {
    }
}
