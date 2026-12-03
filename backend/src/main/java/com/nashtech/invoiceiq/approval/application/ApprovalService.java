package com.nashtech.invoiceiq.approval.application;

import com.nashtech.invoiceiq.approval.domain.ApprovalDecisionType;
import com.nashtech.invoiceiq.approval.domain.ApprovalRequestStatus;
import com.nashtech.invoiceiq.approval.domain.ApprovalTaskStatus;
import com.nashtech.invoiceiq.approval.infrastructure.ApprovalDecisionEntity;
import com.nashtech.invoiceiq.approval.infrastructure.ApprovalDecisionJpaRepository;
import com.nashtech.invoiceiq.approval.infrastructure.ApprovalPolicyEntity;
import com.nashtech.invoiceiq.approval.infrastructure.ApprovalPolicyJpaRepository;
import com.nashtech.invoiceiq.approval.infrastructure.ApprovalRequestEntity;
import com.nashtech.invoiceiq.approval.infrastructure.ApprovalRequestJpaRepository;
import com.nashtech.invoiceiq.approval.infrastructure.ApprovalTaskEntity;
import com.nashtech.invoiceiq.approval.infrastructure.ApprovalTaskJpaRepository;
import com.nashtech.invoiceiq.audit.application.AuditFacade;
import com.nashtech.invoiceiq.audit.application.RecordAuditEventCommand;
import com.nashtech.invoiceiq.audit.domain.ActorType;
import com.nashtech.invoiceiq.common.application.BusinessException;
import com.nashtech.invoiceiq.common.application.ConflictException;
import com.nashtech.invoiceiq.common.application.ForbiddenException;
import com.nashtech.invoiceiq.common.application.ResourceNotFoundException;
import com.nashtech.invoiceiq.common.application.TenantContext;
import com.nashtech.invoiceiq.common.domain.AuthenticatedPrincipal;
import com.nashtech.invoiceiq.common.domain.Role;
import com.nashtech.invoiceiq.invoice.application.InvoiceFacade;
import com.nashtech.invoiceiq.invoice.domain.InvoiceStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ApprovalService {

    private final InvoiceFacade invoiceFacade;
    private final ApprovalPolicyJpaRepository policyRepository;
    private final ApprovalRequestJpaRepository requestRepository;
    private final ApprovalTaskJpaRepository taskRepository;
    private final ApprovalDecisionJpaRepository decisionRepository;
    private final AuditFacade auditFacade;

    @Transactional
    public ApprovalSubmissionView submitForApproval(UUID invoiceId) {
        AuthenticatedPrincipal principal = TenantContext.requirePrincipal();
        UUID orgId = principal.organizationId();

        InvoiceFacade.InvoiceContextView invoice = invoiceFacade.getInvoiceContext(orgId, invoiceId);
        if (invoice.status() != InvoiceStatus.READY_FOR_APPROVAL) {
            throw new ConflictException("Invoice must be in READY_FOR_APPROVAL state; current: " + invoice.status());
        }

        Instant now = Instant.now();
        ApprovalPolicyEntity policy = policyRepository
                .findFirstByOrganizationIdAndIsActiveTrueOrderByPolicyVersionDesc(orgId)
                .orElseGet(() -> policyRepository.save(new ApprovalPolicyEntity(
                        UUID.randomUUID(),
                        orgId,
                        "Default Single-Stage Policy",
                        1,
                        true,
                        Map.of("requireSeparationOfDuties", true, "eligibleRole", "MANAGER"),
                        now
                )));

        UUID requestId = UUID.randomUUID();
        requestRepository.save(new ApprovalRequestEntity(
                requestId,
                orgId,
                invoiceId,
                policy.getId(),
                principal.userId(),
                now
        ));

        UUID taskId = UUID.randomUUID();
        taskRepository.save(new ApprovalTaskEntity(
                taskId,
                orgId,
                requestId,
                null,
                "MANAGER",
                1
        ));

        invoiceFacade.transitionStatus(orgId, invoiceId, InvoiceStatus.PENDING_APPROVAL,
                ActorType.USER, principal.userId(), "Submitted for approval");

        return new ApprovalSubmissionView(requestId, taskId, invoiceId, ApprovalRequestStatus.PENDING);
    }

    @Transactional
    public ApprovalDecisionView decideTask(UUID taskId, ApprovalDecisionType decision, String reason) {
        return decideTask(taskId, decision, reason, false);
    }

    @Transactional
    public ApprovalDecisionView decideTask(
            UUID taskId,
            ApprovalDecisionType decision,
            String reason,
            boolean forceOverride
    ) {
        AuthenticatedPrincipal principal = TenantContext.requirePrincipal();
        UUID orgId = principal.organizationId();

        if (decision == ApprovalDecisionType.REJECTED && (reason == null || reason.isBlank())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "REASON_REQUIRED",
                    "Rejection reason is required");
        }

        ApprovalTaskEntity task = taskRepository.findByIdAndOrganizationId(taskId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Approval task not found"));
        if (task.getStatus() != ApprovalTaskStatus.PENDING) {
            throw new ConflictException("Approval task has already been decided");
        }

        ApprovalRequestEntity request = requestRepository.findByIdAndOrganizationId(task.getApprovalRequestId(), orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Approval request not found"));
        if (request.getStatus() != ApprovalRequestStatus.PENDING) {
            throw new ConflictException("Approval request is not pending");
        }

        InvoiceFacade.InvoiceContextView invoice = invoiceFacade.getInvoiceContext(orgId, request.getInvoiceId());
        if (invoice.status() != InvoiceStatus.PENDING_APPROVAL) {
            throw new ConflictException("Invoice is not pending approval");
        }

        // Enforce mandatory separation of duties unless an ADMIN performs an audited force-override with a reason.
        boolean selfSubmitted = principal.userId().equals(invoice.uploadedBy())
                || principal.userId().equals(request.getSubmittedBy());
        boolean overrideApplied = false;
        if (selfSubmitted) {
            if (!forceOverride) {
                throw new ForbiddenException("Separation of duties prohibits approving or deciding your own invoice");
            }
            if (principal.role() != Role.ADMIN) {
                throw new ForbiddenException("Only ADMIN can perform a force-approval override");
            }
            if (reason == null || reason.isBlank()) {
                throw new BusinessException(HttpStatus.BAD_REQUEST, "REASON_REQUIRED",
                        "Override reason is required for ADMIN self-approval");
            }
            overrideApplied = true;
        }

        Instant now = Instant.now();
        UUID decisionId = UUID.randomUUID();
        decisionRepository.save(new ApprovalDecisionEntity(
                decisionId,
                orgId,
                taskId,
                principal.userId(),
                decision,
                reason != null ? reason.trim() : null,
                now
        ));

        task.markCompleted();
        taskRepository.save(task);

        ApprovalRequestStatus nextReqStatus = decision == ApprovalDecisionType.APPROVED
                ? ApprovalRequestStatus.APPROVED
                : ApprovalRequestStatus.REJECTED;
        request.complete(nextReqStatus, now);
        requestRepository.save(request);

        InvoiceStatus nextInvoiceStatus = decision == ApprovalDecisionType.APPROVED
                ? InvoiceStatus.APPROVED
                : InvoiceStatus.REJECTED;
        invoiceFacade.transitionStatus(orgId, invoice.invoiceId(), nextInvoiceStatus,
                ActorType.USER, principal.userId(), reason != null ? reason : decision.name());

        auditFacade.recordEvent(new RecordAuditEventCommand(
                orgId,
                ActorType.USER,
                principal.userId(),
                overrideApplied ? "APPROVAL_ADMIN_OVERRIDE" : "APPROVAL_DECIDED",
                "INVOICE",
                invoice.invoiceId(),
                null,
                null,
                Map.of(
                        "decision", decision.name(),
                        "taskId", taskId.toString(),
                        "forceOverride", overrideApplied,
                        "reason", reason != null ? reason.trim() : ""
                )
        ));

        return new ApprovalDecisionView(decisionId, taskId, invoice.invoiceId(), decision, nextInvoiceStatus, now);
    }

    @Transactional(readOnly = true)
    public List<PendingApprovalTaskView> listPendingTasks() {
        UUID orgId = TenantContext.requireOrganizationId();
        List<ApprovalTaskEntity> tasks = taskRepository.findAllByOrganizationIdAndStatus(orgId, ApprovalTaskStatus.PENDING);
        if (tasks.isEmpty()) {
            return List.of();
        }
        List<UUID> requestIds = tasks.stream()
                .map(ApprovalTaskEntity::getApprovalRequestId)
                .distinct()
                .toList();
        Map<UUID, UUID> invoiceIdByRequestId = requestRepository.findAllById(requestIds).stream()
                .collect(Collectors.toMap(ApprovalRequestEntity::getId, ApprovalRequestEntity::getInvoiceId));
        return tasks.stream()
                .map(t -> new PendingApprovalTaskView(
                        t.getId(),
                        t.getApprovalRequestId(),
                        invoiceIdByRequestId.get(t.getApprovalRequestId()),
                        t.getAssigneeRoleCode(),
                        t.getStepNumber(),
                        t.getStatus()
                ))
                .toList();
    }

    public record ApprovalSubmissionView(
            UUID approvalRequestId,
            UUID approvalTaskId,
            UUID invoiceId,
            ApprovalRequestStatus status
    ) {
    }

    public record ApprovalDecisionView(
            UUID decisionId,
            UUID approvalTaskId,
            UUID invoiceId,
            ApprovalDecisionType decision,
            InvoiceStatus invoiceStatus,
            Instant decidedAt
    ) {
    }

    public record PendingApprovalTaskView(
            UUID taskId,
            UUID approvalRequestId,
            UUID invoiceId,
            String assigneeRoleCode,
            int stepNumber,
            ApprovalTaskStatus status
    ) {
    }
}
