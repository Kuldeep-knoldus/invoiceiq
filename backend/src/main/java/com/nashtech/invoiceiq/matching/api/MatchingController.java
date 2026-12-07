package com.nashtech.invoiceiq.matching.api;

import com.nashtech.invoiceiq.matching.application.MatchingService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/invoices/{invoiceId}/match/{purchaseOrderId}")
@RequiredArgsConstructor
public class MatchingController {

    private final MatchingService matchingService;

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'USER')")
    public MatchingService.MatchResultView matchInvoiceToPo(
            @PathVariable UUID invoiceId,
            @PathVariable UUID purchaseOrderId
    ) {
        return matchingService.matchInvoiceToPo(invoiceId, purchaseOrderId);
    }
}
