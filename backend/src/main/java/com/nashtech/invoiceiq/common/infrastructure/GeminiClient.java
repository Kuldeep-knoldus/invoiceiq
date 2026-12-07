package com.nashtech.invoiceiq.common.infrastructure;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Shared HTTP client and response-parsing helpers for the Gemini {@code generateContent} API.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class GeminiClient {

    public static RestClient buildRestClient(AiProperties aiProperties, Duration connectTimeout) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(connectTimeout);
        requestFactory.setReadTimeout(Duration.ofSeconds(aiProperties.timeoutSeconds()));
        return RestClient.builder()
                .baseUrl(aiProperties.baseUrl())
                .requestFactory(requestFactory)
                .build();
    }

    @SuppressWarnings("unchecked")
    public static Map<String, Object> postGenerateContent(
            RestClient restClient,
            AiProperties aiProperties,
            Map<String, Object> body
    ) {
        return restClient.post()
                .uri("/v1beta/models/{model}:generateContent", aiProperties.model())
                .header("x-goog-api-key", aiProperties.apiKey())
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(Map.class);
    }

    public static Optional<String> extractFirstText(Map<?, ?> response) {
        if (response == null
                || !(response.get("candidates") instanceof List<?> candidates)
                || candidates.isEmpty()
                || !(candidates.getFirst() instanceof Map<?, ?> firstCandidate)
                || !(firstCandidate.get("content") instanceof Map<?, ?> contentMap)
                || !(contentMap.get("parts") instanceof List<?> parts)
                || parts.isEmpty()
                || !(parts.getFirst() instanceof Map<?, ?> firstPart)
                || firstPart.get("text") == null) {
            return Optional.empty();
        }
        String text = firstPart.get("text").toString().trim();
        return text.isBlank() ? Optional.empty() : Optional.of(text);
    }
}
