package com.nashtech.invoiceiq.integration;

import com.nashtech.invoiceiq.InvoiceIqApplication;
import com.nashtech.invoiceiq.TestcontainersConfiguration;

import org.junit.jupiter.api.AfterEach;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Shared integration-test base so all Spring Boot integration tests reuse a single
 * ApplicationContext and Testcontainers PostgreSQL instance.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(classes = InvoiceIqApplication.class)
@AutoConfigureMockMvc
public abstract class AbstractIntegrationTest {

    private static final Path SHARED_STORAGE_DIR = createTempStorageDir();

    @DynamicPropertySource
    static void registerSharedProperties(DynamicPropertyRegistry registry) {
        registry.add("invoiceiq.storage.local-root", () -> SHARED_STORAGE_DIR.toAbsolutePath().toString());
        registry.add("invoiceiq.ai.api-key", () -> "");
    }

    @AfterEach
    void resetTestHooks() {
        TestcontainersConfiguration.resetModelHandler();
    }

    private static Path createTempStorageDir() {
        try {
            Path dir = Files.createTempDirectory("invoiceiq-test-storage-");
            dir.toFile().deleteOnExit();
            return dir;
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to create temp test storage directory", ex);
        }
    }
}
