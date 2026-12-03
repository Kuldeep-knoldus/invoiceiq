package com.nashtech.invoiceiq.document.infrastructure;

import com.nashtech.invoiceiq.document.application.ObjectStoragePort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

@Component
public class LocalObjectStorageAdapter implements ObjectStoragePort {

    private static final Logger log = LoggerFactory.getLogger(LocalObjectStorageAdapter.class);
    private static final String PROVIDER = "LOCAL_FS";

    private final Path rootPath;
    private final String bucketName;

    public LocalObjectStorageAdapter(StorageProperties properties) {
        this.rootPath = Path.of(properties.localRoot()).toAbsolutePath().normalize();
        this.bucketName = properties.bucketName();
    }

    @Override
    public StoredObject store(
            UUID organizationId,
            UUID documentId,
            String sanitizedFilename,
            String contentType,
            byte[] content
    ) {
        String objectKey = "orgs/%s/invoices/%s/%s".formatted(organizationId, documentId, sanitizedFilename);
        Path target = resolveSafePath(objectKey);
        try {
            Path parent = target.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Files.write(target, content);
            return new StoredObject(PROVIDER, bucketName, objectKey);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to store document object", ex);
        }
    }

    @Override
    public byte[] read(String objectKey) {
        Path target = resolveSafePath(objectKey);
        try {
            return Files.readAllBytes(target);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to read document object", ex);
        }
    }

    @Override
    public void deleteQuietly(String objectKey) {
        try {
            Path target = resolveSafePath(objectKey);
            Files.deleteIfExists(target);
        } catch (Exception ex) {
            log.warn("Failed to clean up stored object {}", objectKey, ex);
        }
    }

    private Path resolveSafePath(String objectKey) {
        Path resolved = rootPath.resolve(objectKey).normalize();
        if (!resolved.startsWith(rootPath)) {
            throw new IllegalArgumentException("Invalid object key path");
        }
        return resolved;
    }
}
