package com.nashtech.invoiceiq.document.application;

import com.nashtech.invoiceiq.common.application.BusinessException;
import com.nashtech.invoiceiq.document.domain.DocumentValidationService;
import com.nashtech.invoiceiq.document.domain.ScanStatus;
import com.nashtech.invoiceiq.document.infrastructure.DocumentEntity;
import com.nashtech.invoiceiq.document.infrastructure.DocumentJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class DocumentService implements DocumentFacade {

    private final DocumentJpaRepository documentRepository;
    private final ObjectStoragePort objectStoragePort;

    @Override
    public DocumentValidationService.ValidatedDocument validateDocument(
            String originalFilename,
            String contentType,
            byte[] content
    ) {
        try {
            return DocumentValidationService.validate(originalFilename, contentType, content);
        } catch (IllegalArgumentException ex) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_DOCUMENT", ex.getMessage());
        }
    }

    @Override
    public ObjectStoragePort.StoredObject storeObject(
            UUID organizationId,
            UUID documentId,
            String sanitizedFilename,
            String contentType,
            byte[] content
    ) {
        return objectStoragePort.store(organizationId, documentId, sanitizedFilename, contentType, content);
    }

    @Override
    public void deleteObjectQuietly(String objectKey) {
        objectStoragePort.deleteQuietly(objectKey);
    }

    @Override
    @Transactional
    public DocumentInfo persistMetadata(
            UUID documentId,
            UUID organizationId,
            ObjectStoragePort.StoredObject storedObject,
            DocumentValidationService.ValidatedDocument validated,
            UUID uploadedBy
    ) {
        DocumentEntity saved = documentRepository.save(new DocumentEntity(
                documentId,
                organizationId,
                storedObject.storageProvider(),
                storedObject.bucketName(),
                storedObject.objectKey(),
                validated.sanitizedFilename(),
                validated.contentType(),
                validated.sizeBytes(),
                validated.sha256Checksum(),
                ScanStatus.PENDING,
                uploadedBy,
                Instant.now()
        ));
        return toInfo(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<DocumentInfo> findByIdAndOrganizationId(UUID documentId, UUID organizationId) {
        return documentRepository.findByIdAndOrganizationId(documentId, organizationId).map(DocumentService::toInfo);
    }

    @Override
    @Transactional(readOnly = true)
    public List<UUID> findDocumentIdsByChecksum(UUID organizationId, String sha256Checksum) {
        if (sha256Checksum == null || sha256Checksum.isBlank()) {
            return List.of();
        }
        return documentRepository
                .findAllByOrganizationIdAndSha256ChecksumOrderByCreatedAtDesc(organizationId, sha256Checksum)
                .stream()
                .map(DocumentEntity::getId)
                .toList();
    }

    @Override
    public byte[] readObject(String objectKey) {
        return objectStoragePort.read(objectKey);
    }

    private static DocumentInfo toInfo(DocumentEntity entity) {
        return new DocumentInfo(
                entity.getId(),
                entity.getOrganizationId(),
                entity.getStorageProvider(),
                entity.getBucketName(),
                entity.getObjectKey(),
                entity.getOriginalFilename(),
                entity.getContentType(),
                entity.getSizeBytes(),
                entity.getSha256Checksum(),
                entity.getScanStatus(),
                entity.getUploadedBy(),
                entity.getCreatedAt()
        );
    }
}
