package com.nashtech.invoiceiq.matching.application;

import java.util.UUID;

public interface MatchingFacade {

    MatchingService.MatchResultView matchInvoiceToPo(UUID invoiceId, UUID purchaseOrderId);
}
