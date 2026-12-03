package com.nashtech.invoiceiq.audit.application;

import com.nashtech.invoiceiq.audit.infrastructure.AuditEventEntity;
import com.nashtech.invoiceiq.audit.infrastructure.AuditEventJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuditService implements AuditFacade {

    private final AuditEventJpaRepository auditRepository;

    @Override
    @Transactional
    public void recordEvent(RecordAuditEventCommand command) {
        auditRepository.save(new AuditEventEntity(
                UUID.randomUUID(),
                command.organizationId(),
                command.actorType(),
                command.actorId(),
                command.actionCode(),
                command.resourceType(),
                command.resourceId(),
                command.correlationId(),
                command.beforeSummary(),
                command.afterSummary(),
                Instant.now()
        ));
    }
}
