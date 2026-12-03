package com.nashtech.invoiceiq.document.infrastructure;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "invoiceiq.storage")
public record StorageProperties(
        @NotBlank String localRoot,
        @NotBlank String bucketName
) {
}
