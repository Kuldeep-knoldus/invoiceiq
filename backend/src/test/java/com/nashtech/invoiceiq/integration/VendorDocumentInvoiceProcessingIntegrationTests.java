package com.nashtech.invoiceiq.integration;

import com.nashtech.invoiceiq.TestcontainersConfiguration;

import com.nashtech.invoiceiq.processing.application.ProcessingJobFacade;
import com.nashtech.invoiceiq.processing.application.ProcessingJobInfo;
import com.nashtech.invoiceiq.processing.domain.JobStatus;
import com.nashtech.invoiceiq.processing.infrastructure.ProcessingJobJpaRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class VendorDocumentInvoiceProcessingIntegrationTests extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProcessingJobFacade processingJobFacade;

    @Autowired
    private ProcessingJobJpaRepository processingJobRepository;

    @Test
    void vendorAndInvoiceUploadIdempotencyQueryDslAndTenantIsolation() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String tokenA = registerOrgAndGetToken("v-a-" + suffix + "@a.test", "org-a-" + suffix);
        String tokenB = registerOrgAndGetToken("v-b-" + suffix + "@b.test", "org-b-" + suffix);

        // Create vendor in Org A
        MvcResult vendorResult = mockMvc.perform(post("/api/v1/vendors")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "vendorCode": "VND-001",
                                  "legalName": "Tata Consultancy Services Ltd",
                                  "countryCode": "IN",
                                  "defaultCurrencyCode": "INR"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.vendorCode").value("VND-001"))
                .andReturn();

        UUID vendorAId = UUID.fromString(readField(vendorResult, "id"));

        // Org B cannot read Org A's vendor
        mockMvc.perform(get("/api/v1/vendors/{id}", vendorAId)
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isNotFound());

        // Spoofed PDF rejected
        MockMultipartFile spoofedPdf = new MockMultipartFile(
                "file",
                "bad.pdf",
                "application/pdf",
                "NOT_A_PDF".getBytes(StandardCharsets.UTF_8)
        );
        mockMvc.perform(multipart("/api/v1/invoices/upload")
                        .file(spoofedPdf)
                        .param("vendorId", vendorAId.toString())
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_DOCUMENT"));

        // Org B cannot upload invoice referencing Org A's vendor
        MockMultipartFile validPdf = new MockMultipartFile(
                "file",
                "invoice-001.pdf",
                "application/pdf",
                "%PDF-1.7\n1 0 obj\n<<>>\nendobj\n".getBytes(StandardCharsets.US_ASCII)
        );
        mockMvc.perform(multipart("/api/v1/invoices/upload")
                        .file(validPdf)
                        .param("vendorId", vendorAId.toString())
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isNotFound());

        // Org A uploads invoice with Idempotency-Key
        String idempotencyKey = "idem-" + suffix;
        MvcResult upload1 = mockMvc.perform(multipart("/api/v1/invoices/upload")
                        .file(validPdf)
                        .param("vendorId", vendorAId.toString())
                        .header("Authorization", "Bearer " + tokenA)
                        .header("Idempotency-Key", idempotencyKey))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("QUEUED"))
                .andExpect(jsonPath("$.deduplicated").value(false))
                .andReturn();

        UUID invoiceId = UUID.fromString(readField(upload1, "invoiceId"));
        UUID jobId = UUID.fromString(readField(upload1, "processingJobId"));

        // Replaying the same Idempotency-Key returns the existing invoice & job without duplicating
        mockMvc.perform(multipart("/api/v1/invoices/upload")
                        .file(validPdf)
                        .param("vendorId", vendorAId.toString())
                        .header("Authorization", "Bearer " + tokenA)
                        .header("Idempotency-Key", idempotencyKey))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.invoiceId").value(invoiceId.toString()))
                .andExpect(jsonPath("$.processingJobId").value(jobId.toString()))
                .andExpect(jsonPath("$.deduplicated").value(true));

        // QueryDSL search in Org A returns the invoice; Org B sees empty
        mockMvc.perform(get("/api/v1/invoices")
                        .param("status", "QUEUED")
                        .param("vendorId", vendorAId.toString())
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(invoiceId.toString()));

        mockMvc.perform(get("/api/v1/invoices")
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0));

        mockMvc.perform(get("/api/v1/invoices/{id}", invoiceId)
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isNotFound());

        // Cancel invoice and verify terminal state enforcement
        mockMvc.perform(post("/api/v1/invoices/{id}/cancel", invoiceId)
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        mockMvc.perform(post("/api/v1/invoices/{id}/cancel", invoiceId)
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isConflict());
    }

    @Test
    void durableProcessingJobClaimRetryAndDeadLetter() throws Exception {
        processingJobRepository.deleteAll();
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String token = registerOrgAndGetToken("job-" + suffix + "@a.test", "job-org-" + suffix);

        MockMultipartFile validPdf = new MockMultipartFile(
                "file",
                "job-invoice.pdf",
                "application/pdf",
                "%PDF-1.7\n1 0 obj\n<<>>\nendobj\n".getBytes(StandardCharsets.US_ASCII)
        );
        MvcResult upload = mockMvc.perform(multipart("/api/v1/invoices/upload")
                        .file(validPdf)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated())
                .andReturn();

        UUID jobId = UUID.fromString(readField(upload, "processingJobId"));

        Optional<ProcessingJobInfo> claimed = processingJobFacade.claimNextJob("worker-1", Duration.ofMinutes(5));
        assertThat(claimed).isPresent();
        assertThat(claimed.get().id()).isEqualTo(jobId);
        assertThat(claimed.get().status()).isEqualTo(JobStatus.CLAIMED);
        assertThat(claimed.get().attemptCount()).isEqualTo(1);

        // Second worker cannot claim while lease is active
        assertThat(processingJobFacade.claimNextJob("worker-2", Duration.ofMinutes(5))).isEmpty();

        // Transient failure -> RETRY_WAIT
        processingJobFacade.markFailed(jobId, "VERTEX_TIMEOUT", "Timed out", true);
        assertThat(processingJobRepository.findById(jobId)).get()
                .satisfies(j -> assertThat(j.getStatus()).isEqualTo(JobStatus.RETRY_WAIT));

        // Permanent failure -> DEAD_LETTER
        processingJobFacade.markFailed(jobId, "CORRUPT_PDF", "Unreadable PDF", false);
        assertThat(processingJobRepository.findById(jobId)).get()
                .satisfies(j -> assertThat(j.getStatus()).isEqualTo(JobStatus.DEAD_LETTER));
    }

    private String registerOrgAndGetToken(String email, String slug) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/register")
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
        return readField(result, "accessToken");
    }

    private String readField(MvcResult result, String field) throws Exception {
        JsonNode root = objectMapper.readTree(result.getResponse().getContentAsString());
        return root.get(field).asText();
    }
}
