package com.nashtech.invoiceiq.common.infrastructure;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * Loads versioned UTF-8 prompt templates from classpath resources.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class PromptLoader {

    public static String load(String resourcePath) {
        ClassPathResource resource = new ClassPathResource(resourcePath);
        try (InputStream in = resource.getInputStream()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to load prompt resource: " + resourcePath, ex);
        }
    }
}
