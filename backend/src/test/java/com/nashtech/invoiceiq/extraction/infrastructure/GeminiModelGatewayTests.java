package com.nashtech.invoiceiq.extraction.infrastructure;

import com.nashtech.invoiceiq.common.infrastructure.AiProperties;
import com.nashtech.invoiceiq.extraction.application.ModelGateway;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class GeminiModelGatewayTests {

        private final GeminiModelGateway gateway = new GeminiModelGateway(
                        new AiProperties("gemini", "https://generativelanguage.googleapis.com", "test-key",
                                        "gemini-2.5-flash", 0.0, 30, 2048, false),
                        new ObjectMapper());

        @Test
        void buildsMultimodalInlineDataRequestForPdf() {
                Map<String, Object> body = gateway.buildGenerateContentBody(new ModelGateway.ModelExtractionRequest(
                                UUID.randomUUID(),
                                UUID.randomUUID(),
                                UUID.randomUUID(),
                                "application/pdf",
                                "%PDF-1.4 sample".getBytes(StandardCharsets.UTF_8),
                                "v1",
                                "v1"));

                @SuppressWarnings("unchecked")
                List<Map<String, Object>> contents = (List<Map<String, Object>>) body.get("contents");
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> parts = (List<Map<String, Object>>) contents.getFirst().get("parts");
                assertThat(parts).hasSize(2);
                assertThat(parts.get(1)).containsKey("inline_data");
        }

        @Test
        void parsesGeminiStructuredJsonResponseAndTokenCounts() throws Exception {
                String jsonPayload = """
                                {
                                  "vendorName": "Nimbus Cloud India Pvt Ltd",
                                  "invoiceNumber": "INV-2026-1001",
                                  "invoiceDate": "2026-11-29",
                                  "currencyCode": "INR",
                                  "totalAmount": 59000.00,
                                  "lineItems": [],
                                  "taxes": [],
                                  "fieldEvidence": [],
                                  "uncertainFields": []
                                }
                                """;
                Map<String, Object> rawResponse = Map.of(
                                "candidates",
                                List.of(Map.of("content", Map.of("parts", List.of(Map.of("text", jsonPayload))))),
                                "usageMetadata", Map.of("promptTokenCount", 420, "candidatesTokenCount", 95));

                ModelGateway.ModelExtractionResponse result = gateway.parseResponse(rawResponse);

                assertThat(result.provider()).isEqualTo("GEMINI");
                assertThat(result.modelName()).isEqualTo("gemini-2.5-flash");
                assertThat(result.inputTokens()).isEqualTo(420);
                assertThat(result.outputTokens()).isEqualTo(95);
                assertThat(result.payload().invoiceNumber()).isEqualTo("INV-2026-1001");
                assertThat(result.payload().totalAmount()).isEqualByComparingTo(new BigDecimal("59000.00"));
        }

        @Test
        void handlesNullPrimitiveLineNumberFromGeminiGracefully() throws Exception {
                String jsonWithNullLineNumber = """
                                {
                                  "vendorName": "Acme Supplies",
                                  "invoiceNumber": "INV-42",
                                  "invoiceDate": "2026-11-29",
                                  "currencyCode": "USD",
                                  "totalAmount": 120.00,
                                  "lineItems": [
                                    { "lineNumber": null, "description": "Paper", "quantity": 2, "unitPrice": 60.00, "lineTotal": 120.00 }
                                  ],
                                  "taxes": [],
                                  "fieldEvidence": [],
                                  "uncertainFields": []
                                }
                                """;
                Map<String, Object> rawResponse = Map.of(
                                "candidates", List.of(Map.of("content",
                                                Map.of("parts", List.of(Map.of("text", jsonWithNullLineNumber))))));

                ModelGateway.ModelExtractionResponse result = gateway.parseResponse(rawResponse);

                assertThat(result.payload().lineItems()).hasSize(1);
                assertThat(result.payload().lineItems().getFirst().lineNumber()).isEqualTo(1);
                assertThat(result.payload().lineItems().getFirst().description()).isEqualTo("Paper");
        }

        @Test
        void normalizesNegativeDiscountMagnitudeFromTemplateInvoices() throws Exception {
                String quickbooksStyleJson = """
                                {
                                  "isInvoice": true,
                                  "vendorName": "Craigs' Landscaping",
                                  "invoiceNumber": "12345",
                                  "invoiceDate": "2024-08-01",
                                  "dueDate": "2024-08-31",
                                  "currencyCode": "USD",
                                  "subtotalAmount": 650.00,
                                  "discountAmount": -65.00,
                                  "taxAmount": 49.73,
                                  "totalAmount": 634.73,
                                  "lineItems": [
                                    { "lineNumber": 1, "description": "Stone work", "quantity": 3.4, "unitPrice": 125.00, "lineTotal": 425.00 },
                                    { "lineNumber": 2, "description": "Mulching, weeding, planting", "quantity": 3, "unitPrice": 75.00, "lineTotal": 225.00 }
                                  ],
                                  "taxes": [],
                                  "fieldEvidence": [],
                                  "uncertainFields": []
                                }
                                """;
                Map<String, Object> rawResponse = Map.of(
                                "candidates", List.of(Map.of("content",
                                                Map.of("parts", List.of(Map.of("text", quickbooksStyleJson))))));

                ModelGateway.ModelExtractionResponse result = gateway.parseResponse(rawResponse);

                assertThat(result.payload().isInvoice()).isTrue();
                assertThat(result.payload().discountAmount()).isEqualByComparingTo(new BigDecimal("65.00"));
                assertThat(result.payload().totalAmount()).isEqualByComparingTo(new BigDecimal("634.73"));
        }
}
