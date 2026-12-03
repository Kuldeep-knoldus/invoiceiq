package com.nashtech.invoiceiq.identity.infrastructure;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "invoiceiq.security.cookie")
public record CookieProperties(
        @NotBlank String refreshTokenName,
        boolean secure,
        @NotBlank String sameSite
) {
}
