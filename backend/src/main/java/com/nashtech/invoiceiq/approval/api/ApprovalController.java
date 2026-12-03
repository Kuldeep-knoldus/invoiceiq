package com.nashtech.invoiceiq.approval.api;

import com.nashtech.invoiceiq.approval.application.ApprovalService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class ApprovalController {

    private final ApprovalService approvalService;

    public ApprovalController(ApprovalService approvalService) {
        this.approvalService = approvalService;
    }

    @PostMapping("/invoices/{invoiceId}/submit-for-approval")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'USER')")
    public ResponseEntity<ApprovalService.ApprovalSubmissionView> submitForApproval(@PathVariable UUID invoiceId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(approvalService.submitForApproval(invoiceId));
    }

    @GetMapping("/approvals/pending")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public List<ApprovalService.PendingApprovalTaskView> listPendingTasks() {
        return approvalService.listPendingTasks();
    }

    @PostMapping("/approvals/tasks/{taskId}/decide")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApprovalService.ApprovalDecisionView decideTask(
            @PathVariable UUID taskId,
            @Valid @RequestBody ApprovalDecisionRequest request
    ) {
        return approvalService.decideTask(taskId, request.decision(), request.reason(), request.forceOverride());
    }
}
