package com.nashtech.invoiceiq.integration;

import com.nashtech.invoiceiq.TestcontainersConfiguration;

import com.nashtech.invoiceiq.duplicate.infrastructure.DuplicateCandidateJpaRepository;
import com.nashtech.invoiceiq.extraction.application.ModelGateway;
import com.nashtech.invoiceiq.extraction.domain.ExtractedInvoicePayload;
import com.nashtech.invoiceiq.orchestration.application.InvoiceProcessingWorker;
import com.nashtech.invoiceiq.processing.infrastructure.ProcessingJobJpaRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class InvoiceProcessingPipelineIntegrationTests extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private InvoiceProcessingWorker processingWorker;

    @Autowired
    private ProcessingJobJpaRepository processingJobRepository;

    @Autowired
    private DuplicateCandidateJpaRepository duplicateRepository;

    @Test
    void processesValidInvoiceToReadyForApprovalAndFlagsDuplicatesNonDestructively() throws Exception {
        processingJobRepository.deleteAll();
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String token = registerOrgAndGetToken("pipe-" + suffix + "@a.test", "pipe-org-" + suffix);

        MvcResult vendorResult = mockMvc.perform(post("/api/v1/vendors")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "vendorCode": "V-PIPE-1",
                                  "legalName": "Infosys Ltd",
                                  "countryCode": "IN",
                                  "defaultCurrencyCode": "INR"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        UUID vendorId = UUID.fromString(readField(vendorResult, "id"));

        TestcontainersConfiguration.setModelHandler(ignored -> new ModelGateway.ModelExtractionResponse(
                "FAKE_TEST",
                "fake-gemini-2.5-pro",
                validGstPayload("INV-2026-" + suffix),
                120,
                80
        ));

        MockMultipartFile pdf = new MockMultipartFile(
                "file",
                "infosys-001.pdf",
                "application/pdf",
                "%PDF-1.7\n1 0 obj\n<<>>\nendobj\n".getBytes(StandardCharsets.US_ASCII)
        );

        MvcResult upload1 = mockMvc.perform(multipart("/api/v1/invoices/upload")
                        .file(pdf)
                        .param("vendorId", vendorId.toString())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated())
                .andReturn();
        UUID invoice1Id = UUID.fromString(readField(upload1, "invoiceId"));

        assertThat(processingWorker.processNextAvailableJob("worker-test")).isTrue();

        mockMvc.perform(get("/api/v1/invoices/{id}", invoice1Id)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("READY_FOR_APPROVAL"))
                .andExpect(jsonPath("$.invoiceNumber").value("INV-2026-" + suffix))
                .andExpect(jsonPath("$.totalAmount").value(1180.0));

        // Upload a second invoice that extracts the same invoice number -> flagged as duplicate -> NEEDS_REVIEW
        MvcResult upload2 = mockMvc.perform(multipart("/api/v1/invoices/upload")
                        .file(pdf)
                        .param("vendorId", vendorId.toString())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated())
                .andReturn();
        UUID invoice2Id = UUID.fromString(readField(upload2, "invoiceId"));

        assertThat(processingWorker.processNextAvailableJob("worker-test")).isTrue();

        mockMvc.perform(get("/api/v1/invoices/{id}", invoice2Id)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("NEEDS_REVIEW"));

        assertThat(duplicateRepository.findAll()).anySatisfy(pair -> {
            assertThat(Long.compareUnsigned(
                    pair.getInvoiceId().getMostSignificantBits(),
                    pair.getCandidateInvoiceId().getMostSignificantBits()
            )).isLessThanOrEqualTo(0);
            assertThat(List.of(pair.getInvoiceId(), pair.getCandidateInvoiceId()))
                    .containsExactlyInAnyOrder(invoice1Id, invoice2Id);
        });
    }

    private static ExtractedInvoicePayload validGstPayload(String invoiceNumber) {
        return new ExtractedInvoicePayload(
                "Infosys Ltd",
                "29AAACN1234F1Z5",
                invoiceNumber,
                LocalDate.of(2026, 11, 1),
                LocalDate.of(2026, 11, 30),
                "INR",
                new BigDecimal("1000.00"),
                BigDecimal.ZERO,
                new BigDecimal("180.00"),
                new BigDecimal("1180.00"),
                List.of(new ExtractedInvoicePayload.ExtractedLineItem(
                        1,
                        "Cloud Consulting Services",
                        "SVC-01",
                        new BigDecimal("2"),
                        "HRS",
                        new BigDecimal("500.00"),
                        BigDecimal.ZERO,
                        new BigDecimal("180.00"),
                        new BigDecimal("1180.00")
                )),
                List.of(new ExtractedInvoicePayload.ExtractedTaxComponent(
                        "IN_GST",
                        "IGST",
                        new BigDecimal("0.180000"),
                        new BigDecimal("1000.00"),
                        new BigDecimal("180.00"),
                        "29"
                )),
                List.of(new ExtractedInvoicePayload.ExtractedFieldEvidence(
                        "invoiceNumber",
                        1,
                        "Invoice No: " + invoiceNumber,
                        null,
                        null
                )),
                List.of()
        );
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

