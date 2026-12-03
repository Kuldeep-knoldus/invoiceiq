package com.nashtech.invoiceiq.document.application;

import java.util.UUID;

public interface ObjectStoragePort {

    StoredObject store(
            UUID organizationId,
            UUID documentId,
            String sanitizedFilename,
            String contentType,
            byte[] content
    );

    byte[] read(String objectKey);

    void deleteQuietly(String objectKey);

    record StoredObject(
            String storageProvider,
            String bucketName,
            String objectKey
    ) {
    }
}
