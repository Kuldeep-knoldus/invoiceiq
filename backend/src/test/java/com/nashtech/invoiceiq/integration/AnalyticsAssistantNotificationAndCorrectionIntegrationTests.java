package com.nashtech.invoiceiq.integration;

import com.nashtech.invoiceiq.TestcontainersConfiguration;

import com.nashtech.invoiceiq.invoice.domain.SourceType;
import com.nashtech.invoiceiq.invoice.infrastructure.InvoiceEntity;
import com.nashtech.invoiceiq.invoice.infrastructure.InvoiceFieldCorrectionJpaRepository;
import com.nashtech.invoiceiq.invoice.infrastructure.InvoiceJpaRepository;
import com.nashtech.invoiceiq.notification.application.NotificationService;
import com.nashtech.invoiceiq.orchestration.application.InvoiceProcessingWorker;
import com.nashtech.invoiceiq.processing.infrastructure.ProcessingJobJpaRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AnalyticsAssistantNotificationAndCorrectionIntegrationTests extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private InvoiceProcessingWorker processingWorker;

    @Autowired
    private ProcessingJobJpaRepository processingJobRepository;

    @Autowired
    private InvoiceFieldCorrectionJpaRepository correctionRepository;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private InvoiceJpaRepository invoiceRepository;

    @Test
    void fieldCorrectionsAnalyticsDashboardAssistantAndNotificationsAreTenantScoped() throws Exception {
        processingJobRepository.deleteAll();
        String suffix = UUID.randomUUID().toString().substring(0, 8);

        MvcResult orgAResult = registerOrg("ops-" + suffix + "@a.test", "ops-org-a-" + suffix);
        String tokenA = readField(orgAResult, "accessToken");
        UUID orgAId = UUID.fromString(readField(orgAResult, "organizationId"));
        UUID userAId = UUID.fromString(readField(orgAResult, "userId"));

        MvcResult orgBResult = registerOrg("ops-" + suffix + "@b.test", "ops-org-b-" + suffix);
        String tokenB = readField(orgBResult, "accessToken");
        UUID orgBId = UUID.fromString(readField(orgBResult, "organizationId"));
        UUID userBId = UUID.fromString(readField(orgBResult, "userId"));

        // Upload invoice with default stub ModelGateway -> missing fields -> NEEDS_REVIEW
        MockMultipartFile pdf = new MockMultipartFile(
                "file", "scan.pdf", "application/pdf",
                "%PDF-1.7\n1 0 obj\n<<>>\nendobj\n".getBytes(StandardCharsets.US_ASCII));
        MvcResult upload = mockMvc.perform(multipart("/api/v1/invoices/upload")
                        .file(pdf)
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isCreated())
                .andReturn();
        UUID invoiceId = UUID.fromString(readField(upload, "invoiceId"));
        UUID docAId = UUID.fromString(readField(upload, "documentId"));

        assertThat(processingWorker.processNextAvailableJob("worker-corr")).isTrue();

        mockMvc.perform(get("/api/v1/invoices/{id}", invoiceId)
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("NEEDS_REVIEW"));

        // Apply field correction -> READY_FOR_APPROVAL
        mockMvc.perform(post("/api/v1/invoices/{id}/corrections", invoiceId)
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "invoiceNumber": "INV-CORR-{{SUFFIX}}",
                                  "invoiceDate": "2026-11-10",
                                  "dueDate": "2026-12-10",
                                  "currencyCode": "INR",
                                  "totalAmount": 2500.00,
                                  "reason": "Entered from scanned PDF"
                                }
                                """.replace("{{SUFFIX}}", suffix)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("READY_FOR_APPROVAL"))
                .andExpect(jsonPath("$.invoiceNumber").value("INV-CORR-" + suffix));

        assertThat(correctionRepository.findAll()).isNotEmpty();

        // Re-correcting when no longer NEEDS_REVIEW returns 409 Conflict
        mockMvc.perform(post("/api/v1/invoices/{id}/corrections", invoiceId)
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "invoiceNumber": "INV-2", "reason": "Retry" }
                                """))
                .andExpect(status().isConflict());

        // Analytics dashboard in Org A shows 1 invoice with 2500.00; Org B sees 0
        mockMvc.perform(get("/api/v1/analytics/dashboard")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalInvoiceCount").value(1))
                .andExpect(jsonPath("$.statusBreakdown[0].totalAmount").value(2500.0));

        mockMvc.perform(get("/api/v1/analytics/dashboard")
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalInvoiceCount").value(0));

        // AI Assistant returns tenant-scoped summary
        mockMvc.perform(post("/api/v1/assistant/query")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "question": "How many invoices are ready for approval?" }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.organizationId").value(orgAId.toString()))
                .andExpect(jsonPath("$.toolsUsed[0]").value("analytics.getDashboard"));

        mockMvc.perform(post("/api/v1/assistant/query")
                        .header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "question": "How many invoices do we have?" }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value(org.hamcrest.Matchers.containsString("No invoices were found")));

        // Notifications are tenant- and user-scoped
        notificationService.sendNotification(orgAId, userAId, "REVIEW_READY", "Invoice Ready", "Check invoice");
        MvcResult notifList = mockMvc.perform(get("/api/v1/notifications")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andReturn();
        UUID notifId = UUID.fromString(
                objectMapper.readTree(notifList.getResponse().getContentAsString())
                        .get("content").get(0).get("id").asString()
        );

        // User B cannot see or mark read User A's notification
        mockMvc.perform(get("/api/v1/notifications")
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0));

        mockMvc.perform(post("/api/v1/notifications/{id}/read", notifId)
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/v1/notifications/{id}/read", notifId)
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.readAt").isNotEmpty());

        // Composite FK defense-in-depth: Org B invoice cannot reference Org A's document
        assertThatThrownBy(() -> invoiceRepository.saveAndFlush(new InvoiceEntity(
                UUID.randomUUID(),
                orgBId,
                null,
                docAId,
                "INR",
                SourceType.WEB_UPLOAD,
                userBId,
                Instant.now()
        ))).isInstanceOf(DataIntegrityViolationException.class);
    }

    private MvcResult registerOrg(String email, String slug) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "{{EMAIL}}",
                                  "password": "StrongPassword!123",
                                  "displayName": "Ops User",
                                  "organizationName": "Org {{SLUG}}",
                                  "organizationSlug": "{{SLUG}}"
                                }
                                """.replace("{{EMAIL}}", email).replace("{{SLUG}}", slug)))
                .andExpect(status().isCreated())
                .andReturn();
    }

    private String readField(MvcResult result, String field) throws Exception {
        JsonNode root = objectMapper.readTree(result.getResponse().getContentAsString());
        return root.get(field).asString();
    }
}
