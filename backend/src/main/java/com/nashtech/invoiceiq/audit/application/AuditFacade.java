package com.nashtech.invoiceiq.audit.application;

public interface AuditFacade {
    void recordEvent(RecordAuditEventCommand command);
}
