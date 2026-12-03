package com.nashtech.invoiceiq.audit.application;

import com.nashtech.invoiceiq.audit.domain.ActorType;

import java.util.Map;
import java.util.UUID;

public record RecordAuditEventCommand(
        UUID organizationId,
        ActorType actorType,
        UUID actorId,
        String actionCode,
        String resourceType,
        UUID resourceId,
        String correlationId,
        Map<String, Object> beforeSummary,
        Map<String, Object> afterSummary
) {
}
