package com.nashtech.invoiceiq.unit;

import com.nashtech.invoiceiq.aiassistant.application.AiAssistantService;
import com.nashtech.invoiceiq.analytics.application.AnalyticsService;
import com.nashtech.invoiceiq.common.domain.AuthenticatedPrincipal;
import com.nashtech.invoiceiq.common.domain.Role;
import com.nashtech.invoiceiq.common.infrastructure.AiProperties;
import com.nashtech.invoiceiq.document.application.DocumentFacade;
import com.nashtech.invoiceiq.document.application.DocumentInfo;
import com.nashtech.invoiceiq.document.domain.ScanStatus;
import com.nashtech.invoiceiq.extraction.application.ExtractionFacade;
import com.nashtech.invoiceiq.extraction.application.ExtractionService;
import com.nashtech.invoiceiq.extraction.application.ModelGateway;
import com.nashtech.invoiceiq.extraction.domain.ExtractedInvoicePayload;
import com.nashtech.invoiceiq.extraction.domain.ExtractionValidationStatus;
import com.nashtech.invoiceiq.extraction.infrastructure.AiExecutionJpaRepository;
import com.nashtech.invoiceiq.extraction.infrastructure.InvoiceExtractionEntity;
import com.nashtech.invoiceiq.extraction.infrastructure.InvoiceExtractionJpaRepository;
import com.nashtech.invoiceiq.extraction.infrastructure.InvoiceFieldEvidenceJpaRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class CostOptimizationTests {

        @AfterEach
        void clearSecurityContext() {
                SecurityContextHolder.clearContext();
        }

        @Test
        void aiAssistantSkipsGeminiWhenOrganizationHasZeroInvoices() {
                AnalyticsService analyticsService = mock(AnalyticsService.class);
                UUID orgId = UUID.randomUUID();
                AuthenticatedPrincipal principal = new AuthenticatedPrincipal(
                                UUID.randomUUID(), orgId, "user@example.com", Role.USER);
                SecurityContextHolder.getContext().setAuthentication(
                                new UsernamePasswordAuthenticationToken(principal, null, List.of()));

                when(analyticsService.getDashboard(any(), any())).thenReturn(
                                new AnalyticsService.DashboardSummaryView(
                                                LocalDate.of(2026, 12, 1),
                                                LocalDate.of(2026, 12, 4),
                                                0L,
                                                List.of()));

                AiProperties props = new AiProperties(
                                "gemini",
                                "http://localhost:1",
                                "fake-key",
                                "gemini-2.5-flash",
                                0.2,
                                5,
                                1024,
                                false);
                AiAssistantService service = new AiAssistantService(analyticsService, props, new ObjectMapper());

                AiAssistantService.AssistantResponse response = service.answerQuestion("How many invoices?", null,
                                null);
                assertThat(response.answer()).contains("No invoices were found");
        }

        @Test
        void extractionServiceReusesCachedExtractionByChecksumWithoutCallingModelGateway() {
                DocumentFacade documentFacade = mock(DocumentFacade.class);
                ModelGateway modelGateway = mock(ModelGateway.class);
                AiExecutionJpaRepository aiExecutionRepo = mock(AiExecutionJpaRepository.class);
                InvoiceExtractionJpaRepository extractionRepo = mock(InvoiceExtractionJpaRepository.class);
                InvoiceFieldEvidenceJpaRepository evidenceRepo = mock(InvoiceFieldEvidenceJpaRepository.class);
                TransactionTemplate txTemplate = new TransactionTemplate() {
                        @Override
                        public <T> T execute(TransactionCallback<T> action) {
                                return action.doInTransaction(mock(TransactionStatus.class));
                        }
                };
                ObjectMapper objectMapper = new ObjectMapper();

                UUID orgId = UUID.randomUUID();
                UUID newInvoiceId = UUID.randomUUID();
                UUID newDocId = UUID.randomUUID();
                UUID oldDocId = UUID.randomUUID();
                UUID jobId = UUID.randomUUID();
                String checksum = "abc123sha256";

                when(extractionRepo.findFirstByOrganizationIdAndInvoiceIdOrderByCreatedAtDesc(orgId, newInvoiceId))
                                .thenReturn(Optional.empty());
                when(documentFacade.findByIdAndOrganizationId(newDocId, orgId)).thenReturn(Optional.of(
                                new DocumentInfo(
                                                newDocId, orgId, "LOCAL_FS", "local", "key-new", "inv.pdf",
                                                "application/pdf", 1200L, checksum, ScanStatus.PENDING,
                                                UUID.randomUUID(), Instant.now())));
                when(documentFacade.findDocumentIdsByChecksum(orgId, checksum)).thenReturn(List.of(newDocId, oldDocId));

                ExtractedInvoicePayload samplePayload = new ExtractedInvoicePayload(
                                "Acme Corp",
                                "29ABCDE1234F1Z5",
                                "INV-100",
                                LocalDate.of(2026, 12, 1),
                                LocalDate.of(2026, 12, 31),
                                "INR",
                                new BigDecimal("100.00"),
                                new BigDecimal("18.00"),
                                BigDecimal.ZERO,
                                new BigDecimal("118.00"),
                                List.of(),
                                List.of(),
                                List.of(),
                                List.of(),
                                true,
                                null);
                @SuppressWarnings("unchecked")
                Map<String, Object> resultMap = objectMapper.convertValue(samplePayload, Map.class);
                InvoiceExtractionEntity cachedEntity = new InvoiceExtractionEntity(
                                UUID.randomUUID(), orgId, UUID.randomUUID(), oldDocId,
                                "extract-v1", "gemini", "gemini-2.5-flash", "invoice-schema-v1",
                                resultMap, ExtractionValidationStatus.VALID, Instant.now());
                when(extractionRepo.findFirstByOrganizationIdAndDocumentIdOrderByCreatedAtDesc(orgId, oldDocId))
                                .thenReturn(Optional.of(cachedEntity));

                ExtractionService service = new ExtractionService(
                                documentFacade, modelGateway, aiExecutionRepo, extractionRepo, evidenceRepo, txTemplate,
                                objectMapper);

                ExtractionFacade.ExtractionResult result = service.extractAndPersist(
                                new ExtractionFacade.ExtractInvoiceCommand(orgId, newInvoiceId, newDocId, jobId,
                                                "key-new", "application/pdf"));

                assertThat(result.payload().invoiceNumber()).isEqualTo("INV-100");
                assertThat(result.validationStatus()).isEqualTo(ExtractionValidationStatus.VALID);
                verifyNoInteractions(modelGateway);
        }
}
