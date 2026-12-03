package com.nashtech.invoiceiq.extraction.infrastructure;

import com.nashtech.invoiceiq.common.infrastructure.AiProperties;
import com.nashtech.invoiceiq.extraction.application.ModelGateway;
import com.nashtech.invoiceiq.extraction.domain.ExtractedInvoicePayload;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;

/**
 * Google Gemini ModelGateway using {@code /v1beta/models/{model}:generateContent}
 * configured via {@code invoiceiq.ai.*} ({@link AiProperties}).
 * Supports PDF, JPEG, and PNG natively via multimodal {@code inline_data}.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "invoiceiq.ai.provider", havingValue = "gemini")
public class GeminiModelGateway implements ModelGateway {

    private static final String EXTRACTION_PROMPT_RESOURCE = "prompts/invoice-extraction-v1.txt";
    private static final String EXTRACTION_PROMPT = loadPrompt(EXTRACTION_PROMPT_RESOURCE);

    private static String loadPrompt(String resourcePath) {
        ClassPathResource resource = new ClassPathResource(resourcePath);
        try (InputStream in = resource.getInputStream()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to load prompt resource: " + resourcePath, ex);
        }
    }

    private final AiProperties aiProperties;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;

    public GeminiModelGateway(AiProperties aiProperties, ObjectMapper objectMapper) {
        this.aiProperties = aiProperties;
        this.objectMapper = objectMapper.rebuild()
                .disable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
                .build();
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(5));
        requestFactory.setReadTimeout(Duration.ofSeconds(aiProperties.timeoutSeconds()));
        this.restClient = RestClient.builder()
                .baseUrl(aiProperties.baseUrl())
                .requestFactory(requestFactory)
                .build();
    }

    @Override
    public ModelExtractionResponse extractInvoice(ModelExtractionRequest request) {
        if (aiProperties.apiKey() == null || aiProperties.apiKey().isBlank()) {
            log.warn("Gemini provider selected but GEMINI_API_KEY is blank; routing invoice {} to human review", request.invoiceId());
            return uncertainFallback("GEMINI_API_KEY_MISSING");
        }
        try {
            log.info("Calling Gemini API for invoice {} [model={}, contentType={}]",
                    request.invoiceId(), aiProperties.model(), request.contentType());
            Map<String, Object> body = buildGenerateContentBody(request);
            Map<String, Object> response = postWithRetry(body);

            ModelExtractionResponse parsed = parseResponse(response);
            log.info("Gemini extraction completed for invoice {} [model={}, inputTokens={}, outputTokens={}]",
                    request.invoiceId(), aiProperties.model(), parsed.inputTokens(), parsed.outputTokens());
            return parsed;
        } catch (HttpStatusCodeException ex) {
            log.warn("Gemini extraction HTTP error for invoice {} using model {}: {}",
                    request.invoiceId(), aiProperties.model(), ex.getStatusCode());
            return uncertainFallback("GEMINI_API_HTTP_" + ex.getStatusCode().value());
        } catch (Exception ex) {
            log.warn("Gemini extraction failed for invoice {} using model {}: {}",
                    request.invoiceId(), aiProperties.model(), ex.getMessage());
            return uncertainFallback("GEMINI_API_ERROR");
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> postWithRetry(Map<String, Object> body) throws InterruptedException {
        try {
            return restClient.post()
                    .uri("/v1beta/models/{model}:generateContent", aiProperties.model())
                    .header("x-goog-api-key", aiProperties.apiKey())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(Map.class);
        } catch (HttpServerErrorException.ServiceUnavailable | HttpClientErrorException.TooManyRequests transientEx) {
            log.info("Gemini returned transient {} — retrying once after 1500ms", transientEx.getStatusCode());
            Thread.sleep(1500);
            return restClient.post()
                    .uri("/v1beta/models/{model}:generateContent", aiProperties.model())
                    .header("x-goog-api-key", aiProperties.apiKey())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(Map.class);
        }
    }

    Map<String, Object> buildGenerateContentBody(ModelExtractionRequest request) {
        List<Map<String, Object>> parts;
        byte[] bytes = request.documentBytes();
        String contentType = request.contentType();

        if (bytes != null && bytes.length > 0 && isMultimodalType(contentType)) {
            parts = List.of(
                    Map.of("text", EXTRACTION_PROMPT),
                    Map.of("inline_data", Map.of(
                            "mime_type", contentType,
                            "data", Base64.getEncoder().encodeToString(bytes)
                    ))
            );
        } else {
            String textSnippet = bytes == null
                    ? ""
                    : new String(bytes, 0, Math.min(bytes.length, 16_000), StandardCharsets.UTF_8);
            parts = List.of(Map.of("text", EXTRACTION_PROMPT + "\nDocument content:\n" + textSnippet));
        }

        return Map.of(
                "contents", List.of(Map.of("parts", parts)),
                "generationConfig", Map.of(
                        "temperature", aiProperties.temperature(),
                        "maxOutputTokens", aiProperties.maxTokens(),
                        "responseMimeType", "application/json"
                )
        );
    }

    ModelExtractionResponse parseResponse(Map<String, Object> response) throws Exception {
        if (response == null || !(response.get("candidates") instanceof List<?> candidates) || candidates.isEmpty()) {
            return uncertainFallback("GEMINI_EMPTY_RESPONSE");
        }
        if (!(candidates.getFirst() instanceof Map<?, ?> firstCandidate)
                || !(firstCandidate.get("content") instanceof Map<?, ?> contentMap)
                || !(contentMap.get("parts") instanceof List<?> parts)
                || parts.isEmpty()
                || !(parts.getFirst() instanceof Map<?, ?> firstPart)
                || firstPart.get("text") == null) {
            return uncertainFallback("GEMINI_EMPTY_RESPONSE");
        }

        ExtractedInvoicePayload rawPayload = objectMapper.readValue(
                firstPart.get("text").toString(),
                ExtractedInvoicePayload.class
        );
        ExtractedInvoicePayload payload = normalizeLineNumbers(rawPayload);

        Integer inputTokens = null;
        Integer outputTokens = null;
        if (response.get("usageMetadata") instanceof Map<?, ?> usage) {
            inputTokens = toInt(usage.get("promptTokenCount"));
            outputTokens = toInt(usage.get("candidatesTokenCount"));
        }
        return new ModelExtractionResponse("GEMINI", aiProperties.model(), payload, inputTokens, outputTokens);
    }

    private static ExtractedInvoicePayload normalizeLineNumbers(ExtractedInvoicePayload payload) {
        if (payload == null) {
            return null;
        }
        List<ExtractedInvoicePayload.ExtractedLineItem> normalized = payload.lineItems();
        if (payload.lineItems() != null && !payload.lineItems().isEmpty()) {
            normalized = new ArrayList<>(payload.lineItems().size());
            for (int i = 0; i < payload.lineItems().size(); i++) {
                ExtractedInvoicePayload.ExtractedLineItem item = payload.lineItems().get(i);
                int lineNo = item.lineNumber() > 0 ? item.lineNumber() : i + 1;
                BigDecimal lineDiscount = item.discountAmount() != null && item.discountAmount().signum() < 0
                        ? item.discountAmount().abs()
                        : item.discountAmount();
                normalized.add(new ExtractedInvoicePayload.ExtractedLineItem(
                        lineNo,
                        item.description(),
                        item.vendorItemCode(),
                        item.quantity(),
                        item.unitOfMeasure(),
                        item.unitPrice(),
                        lineDiscount,
                        item.taxAmount(),
                        item.lineTotal()
                ));
            }
        }
        BigDecimal headerDiscount = payload.discountAmount() != null && payload.discountAmount().signum() < 0
                ? payload.discountAmount().abs()
                : payload.discountAmount();
        return new ExtractedInvoicePayload(
                payload.vendorName(),
                payload.vendorTaxId(),
                payload.invoiceNumber(),
                payload.invoiceDate(),
                payload.dueDate(),
                payload.currencyCode(),
                payload.subtotalAmount(),
                headerDiscount,
                payload.taxAmount(),
                payload.totalAmount(),
                normalized,
                payload.taxes(),
                payload.fieldEvidence(),
                payload.uncertainFields(),
                payload.isInvoice(),
                payload.rejectionReason()
        );
    }

    private static boolean isMultimodalType(String contentType) {
        if (contentType == null) {
            return false;
        }
        String normalized = contentType.trim().toLowerCase(java.util.Locale.ROOT);
        return "application/pdf".equals(normalized) || normalized.startsWith("image/");
    }

    private ModelExtractionResponse uncertainFallback(String errorCategory) {
        ExtractedInvoicePayload emptyPayload = new ExtractedInvoicePayload(
                null, null, null, null, null, null, null, null, null, null,
                List.of(), List.of(), List.of(),
                List.of("invoiceNumber", "invoiceDate", "currencyCode", "totalAmount")
        );
        return new ModelExtractionResponse("GEMINI", aiProperties.model(), emptyPayload, null, null, errorCategory);
    }

    private static Integer toInt(Object value) {
        return value instanceof Number n ? n.intValue() : null;
    }
}
