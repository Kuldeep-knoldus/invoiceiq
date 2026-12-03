package com.nashtech.invoiceiq.integration;

import com.nashtech.invoiceiq.TestcontainersConfiguration;

import com.nashtech.invoiceiq.common.domain.Role;
import com.nashtech.invoiceiq.extraction.application.ModelGateway;
import com.nashtech.invoiceiq.extraction.domain.ExtractedInvoicePayload;
import com.nashtech.invoiceiq.identity.domain.MembershipStatus;
import com.nashtech.invoiceiq.identity.domain.UserStatus;
import com.nashtech.invoiceiq.identity.infrastructure.OrganizationMembershipEntity;
import com.nashtech.invoiceiq.identity.infrastructure.OrganizationMembershipJpaRepository;
import com.nashtech.invoiceiq.identity.infrastructure.UserAccountEntity;
import com.nashtech.invoiceiq.identity.infrastructure.UserAccountJpaRepository;
import com.nashtech.invoiceiq.orchestration.application.InvoiceProcessingWorker;
import com.nashtech.invoiceiq.processing.infrastructure.ProcessingJobJpaRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PoMatchingAndApprovalIntegrationTests extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private InvoiceProcessingWorker processingWorker;

    @Autowired
    private ProcessingJobJpaRepository processingJobRepository;

    @Autowired
    private UserAccountJpaRepository userRepository;

    @Autowired
    private OrganizationMembershipJpaRepository membershipRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void poMatchingAndApprovalSeparationOfDutiesAndDoubleDecisionPrevention() throws Exception {
        processingJobRepository.deleteAll();
        TestcontainersConfiguration.setModelHandler(req -> new ModelGateway.ModelExtractionResponse(
                "FAKE_TEST",
                "fake-gemini",
                new ExtractedInvoicePayload(
                        "Wipro Ltd",
                        "29AAACW1234F1Z5",
                        "INV-PO-" + req.invoiceId().toString().substring(0, 8),
                        LocalDate.of(2026, 11, 1),
                        LocalDate.of(2026, 11, 30),
                        "INR",
                        new BigDecimal("1000.00"),
                        BigDecimal.ZERO,
                        new BigDecimal("180.00"),
                        new BigDecimal("1180.00"),
                        List.of(new ExtractedInvoicePayload.ExtractedLineItem(
                                1, "Consulting", "SVC-01",
                                new BigDecimal("2"), "HRS", new BigDecimal("500.00"),
                                BigDecimal.ZERO, new BigDecimal("180.00"), new BigDecimal("1180.00")
                        )),
                        List.of(new ExtractedInvoicePayload.ExtractedTaxComponent(
                                "IN_GST", "IGST", new BigDecimal("0.180000"),
                                new BigDecimal("1000.00"), new BigDecimal("180.00"), "29"
                        )),
                        List.of(),
                        List.of()
                ),
                100,
                60
        ));
        String suffix = UUID.randomUUID().toString().substring(0, 8);

        MvcResult orgAResult = registerOrg("uploader-" + suffix + "@a.test", "po-org-a-" + suffix);
        String uploaderToken = readField(orgAResult, "accessToken");
        UUID orgAId = UUID.fromString(readField(orgAResult, "organizationId"));

        String orgBToken = readField(registerOrg("other-" + suffix + "@b.test", "po-org-b-" + suffix), "accessToken");

        // Create second user (APPROVER) in Org A
        String approverEmail = "approver-" + suffix + "@a.test";
        UUID approverId = UUID.randomUUID();
        Instant now = Instant.now();
        userRepository.save(new UserAccountEntity(
                approverId, approverEmail, "Approver User",
                passwordEncoder.encode("StrongPassword!123"), "LOCAL", UserStatus.ACTIVE, now));
        membershipRepository.save(new OrganizationMembershipEntity(
                UUID.randomUUID(), orgAId, approverId, Role.MANAGER, MembershipStatus.ACTIVE, now));

        String approverToken = loginAndGetToken(approverEmail, "StrongPassword!123", orgAId);

        // Create vendor and PO in Org A
        UUID vendorId = UUID.fromString(readField(mockMvc.perform(post("/api/v1/vendors")
                        .header("Authorization", "Bearer " + uploaderToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "vendorCode": "V-PO-1",
                                  "legalName": "Wipro Ltd",
                                  "countryCode": "IN",
                                  "defaultCurrencyCode": "INR"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn(), "id"));

        UUID poId = UUID.fromString(readField(mockMvc.perform(post("/api/v1/purchase-orders")
                        .header("Authorization", "Bearer " + uploaderToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "vendorId": "{{VENDOR_ID}}",
                                  "poNumber": "PO-2026-{{SUFFIX}}",
                                  "orderDate": "2026-11-01",
                                  "lines": [
                                    {
                                      "description": "Consulting",
                                      "itemCode": "SVC-01",
                                      "orderedQuantity": 2,
                                      "unitPrice": 500.00
                                    }
                                  ]
                                }
                                """.replace("{{VENDOR_ID}}", vendorId.toString()).replace("{{SUFFIX}}", suffix)))
                .andExpect(status().isCreated())
                .andReturn(), "id"));

        // Upload invoice and process to READY_FOR_APPROVAL
        MockMultipartFile pdf = new MockMultipartFile(
                "file", "wipro.pdf", "application/pdf",
                "%PDF-1.7\n1 0 obj\n<<>>\nendobj\n".getBytes(StandardCharsets.US_ASCII));
        UUID invoiceId = UUID.fromString(readField(mockMvc.perform(multipart("/api/v1/invoices/upload")
                        .file(pdf)
                        .param("vendorId", vendorId.toString())
                        .header("Authorization", "Bearer " + uploaderToken))
                .andExpect(status().isCreated())
                .andReturn(), "invoiceId"));

        assertThat(processingWorker.processNextAvailableJob("worker-po")).isTrue();

        // Match invoice to PO
        mockMvc.perform(post("/api/v1/invoices/{invoiceId}/match/{poId}", invoiceId, poId)
                        .header("Authorization", "Bearer " + uploaderToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.matchStatus").value("MATCHED"));

        // Submit for approval
        UUID taskId = UUID.fromString(readField(mockMvc.perform(
                        post("/api/v1/invoices/{invoiceId}/submit-for-approval", invoiceId)
                                .header("Authorization", "Bearer " + uploaderToken))
                .andExpect(status().isCreated())
                .andReturn(), "approvalTaskId"));

        // Uploader/submitter cannot self-approve (separation of duties -> 403)
        mockMvc.perform(post("/api/v1/approvals/tasks/{taskId}/decide", taskId)
                        .header("Authorization", "Bearer " + uploaderToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "decision": "APPROVED", "reason": "Self approve attempt" }
                                """))
                .andExpect(status().isForbidden());

        // Cross-tenant user cannot decide Org A's task (404)
        mockMvc.perform(post("/api/v1/approvals/tasks/{taskId}/decide", taskId)
                        .header("Authorization", "Bearer " + orgBToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "decision": "APPROVED", "reason": "Cross tenant attempt" }
                                """))
                .andExpect(status().isNotFound());

        // Eligible second APPROVER approves -> APPROVED
        mockMvc.perform(post("/api/v1/approvals/tasks/{taskId}/decide", taskId)
                        .header("Authorization", "Bearer " + approverToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "decision": "APPROVED", "reason": "PO matched and verified" }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.invoiceStatus").value("APPROVED"));

        mockMvc.perform(get("/api/v1/invoices/{id}", invoiceId)
                        .header("Authorization", "Bearer " + uploaderToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));

        // Double decision rejected (409 Conflict)
        mockMvc.perform(post("/api/v1/approvals/tasks/{taskId}/decide", taskId)
                        .header("Authorization", "Bearer " + approverToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "decision": "REJECTED", "reason": "Second attempt" }
                                """))
                .andExpect(status().isConflict());
    }

    private MvcResult registerOrg(String email, String slug) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "{{EMAIL}}",
                                  "password": "StrongPassword!123",
                                  "displayName": "Admin",
                                  "organizationName": "Org {{SLUG}}",
                                  "organizationSlug": "{{SLUG}}"
                                }
                                """.replace("{{EMAIL}}", email).replace("{{SLUG}}", slug)))
                .andExpect(status().isCreated())
                .andReturn();
    }

    private String loginAndGetToken(String email, String password, UUID orgId) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "{{EMAIL}}",
                                  "password": "{{PASSWORD}}",
                                  "organizationId": "{{ORG_ID}}"
                                }
                                """.replace("{{EMAIL}}", email).replace("{{PASSWORD}}", password).replace("{{ORG_ID}}", orgId.toString())))
                .andExpect(status().isOk())
                .andReturn();
        return readField(result, "accessToken");
    }

    private String readField(MvcResult result, String field) throws Exception {
        JsonNode root = objectMapper.readTree(result.getResponse().getContentAsString());
        return root.get(field).asText();
    }
}
