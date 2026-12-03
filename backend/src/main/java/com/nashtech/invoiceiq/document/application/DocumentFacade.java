package com.nashtech.invoiceiq.document.application;

import com.nashtech.invoiceiq.document.domain.DocumentValidationService;

import java.util.Optional;
import java.util.UUID;

public interface DocumentFacade {

    DocumentValidationService.ValidatedDocument validateDocument(
            String originalFilename,
            String contentType,
            byte[] content
    );

    ObjectStoragePort.StoredObject storeObject(
            UUID organizationId,
            UUID documentId,
            String sanitizedFilename,
            String contentType,
            byte[] content
    );

    void deleteObjectQuietly(String objectKey);

    DocumentInfo persistMetadata(
            UUID documentId,
            UUID organizationId,
            ObjectStoragePort.StoredObject storedObject,
            DocumentValidationService.ValidatedDocument validated,
            UUID uploadedBy
    );

    Optional<DocumentInfo> findByIdAndOrganizationId(UUID documentId, UUID organizationId);

    byte[] readObject(String objectKey);
}
