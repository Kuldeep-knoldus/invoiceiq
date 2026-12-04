package com.nashtech.invoiceiq.aiassistant.application;

import com.nashtech.invoiceiq.analytics.application.AnalyticsService;
import com.nashtech.invoiceiq.common.application.TenantContext;
import com.nashtech.invoiceiq.common.domain.AuthenticatedPrincipal;
import com.nashtech.invoiceiq.common.infrastructure.AiProperties;
import com.nashtech.invoiceiq.common.infrastructure.PromptLoader;
import com.nashtech.invoiceiq.invoice.application.InvoiceFacade;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Tenant-scoped read-only financial Q&A assistant (FR-062, FR-063, docs/04 §B2-B3).
 * Executes only allowlisted backend queries derived from server-side TenantContext
 * and never invents values or accesses another tenant's records.
 */
@Slf4j
@Service
public class AiAssistantService {

    private static final String ASSISTANT_PROMPT_RESOURCE = "prompts/financial-assistant-v1.txt";
    private static final String ASSISTANT_PROMPT_TEMPLATE = PromptLoader.load(ASSISTANT_PROMPT_RESOURCE);

    private final AnalyticsService analyticsService;
    private final AiProperties aiProperties;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;

    public AiAssistantService(
            AnalyticsService analyticsService,
            AiProperties aiProperties,
            ObjectMapper objectMapper
    ) {
        this.analyticsService = analyticsService;
        this.aiProperties = aiProperties;
        this.objectMapper = objectMapper;
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(3));
        requestFactory.setReadTimeout(Duration.ofSeconds(aiProperties.timeoutSeconds()));
        this.restClient = RestClient.builder()
                .baseUrl(aiProperties.baseUrl())
                .requestFactory(requestFactory)
                .build();
    }

    @Transactional(readOnly = true)
    public AssistantResponse answerQuestion(String question, LocalDate fromDate, LocalDate toDate) {
        AuthenticatedPrincipal principal = TenantContext.requirePrincipal();
        AnalyticsService.DashboardSummaryView dashboard = analyticsService.getDashboard(fromDate, toDate);

        String summary;
        if (dashboard.totalInvoiceCount() == 0) {
            summary = "No invoices were found for your organization between %s and %s."
                    .formatted(dashboard.fromDate(), dashboard.toDate());
        } else {
            String breakdownText = dashboard.statusBreakdown().stream()
                    .map(s -> "%s (%s): %d invoice(s), total %s".formatted(
                            s.status(), s.currencyCode(), s.count(), s.totalAmount()))
                    .collect(Collectors.joining("; "));
            summary = "Between %s and %s, your organization has %d invoice(s): %s."
                    .formatted(dashboard.fromDate(), dashboard.toDate(), dashboard.totalInvoiceCount(), breakdownText);
        }

        String answer = dashboard.totalInvoiceCount() > 0
                && "gemini".equalsIgnoreCase(aiProperties.provider())
                && aiProperties.apiKey() != null
                && !aiProperties.apiKey().isBlank()
                ? tryGeminiAnswer(question, dashboard, summary)
                : summary;

        return new AssistantResponse(
                principal.organizationId(),
                question,
                answer,
                dashboard.fromDate(),
                dashboard.toDate(),
                dashboard.statusBreakdown(),
                List.of("analytics.getDashboard")
        );
    }

    private String tryGeminiAnswer(
            String question,
            AnalyticsService.DashboardSummaryView dashboard,
            String deterministicFallback
    ) {
        try {
            log.info("Calling Gemini Financial Q&A [model={}]", aiProperties.model());
            String contextJson = objectMapper.writeValueAsString(dashboard);
            Map<String, Object> body = getStringObjectMap(question, contextJson);

            @SuppressWarnings("unchecked")
            Map<String, Object> response = restClient.post()
                    .uri("/v1beta/models/{model}:generateContent", aiProperties.model())
                    .header("x-goog-api-key", aiProperties.apiKey())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(Map.class);

            if (response != null
                    && response.get("candidates") instanceof List<?> candidates
                    && !candidates.isEmpty()
                    && candidates.getFirst() instanceof Map<?, ?> firstCandidate
                    && firstCandidate.get("content") instanceof Map<?, ?> contentMap
                    && contentMap.get("parts") instanceof List<?> parts
                    && !parts.isEmpty()
                    && parts.getFirst() instanceof Map<?, ?> firstPart
                    && firstPart.get("text") != null) {
                String text = firstPart.get("text").toString().trim();
                if (!text.isBlank()) {
                    return text;
                }
            }
        } catch (Exception ex) {
            log.debug("Gemini assistant fallback to deterministic summary: {}", ex.getMessage());
        }
        return deterministicFallback;
    }

    private @NonNull Map<String, Object> getStringObjectMap(String question, String contextJson) {
        String prompt = ASSISTANT_PROMPT_TEMPLATE
                .replace("{{DATA}}", contextJson)
                .replace("{{QUESTION}}", question);

        Map<String, Object> body = Map.of(
                "contents", List.of(Map.of("parts", List.of(Map.of("text", prompt)))),
                "generationConfig", Map.of(
                        "temperature", aiProperties.temperature(),
                        "maxOutputTokens", aiProperties.maxTokens()
                )
        );
        return body;
    }

    public record AssistantResponse(
            java.util.UUID organizationId,
            String question,
            String answer,
            LocalDate appliedFromDate,
            LocalDate appliedToDate,
            List<InvoiceFacade.StatusAggregate> data,
            List<String> toolsUsed
    ) {
    }
}
