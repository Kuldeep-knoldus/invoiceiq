package com.nashtech.invoiceiq.common.infrastructure;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "invoiceiq.ai")
public record AiProperties(
        @NotBlank String provider,
        @NotBlank String baseUrl,
        String apiKey,
        @NotBlank String model,
        @DecimalMin("0.0") @DecimalMax("2.0") double temperature,
        @Min(5) int timeoutSeconds,
        @Min(128) int maxTokens,
        boolean assistantUseLlm) {
}
