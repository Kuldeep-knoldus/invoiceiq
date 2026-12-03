package com.nashtech.invoiceiq.document.application;

import com.nashtech.invoiceiq.document.domain.ScanStatus;

import java.time.Instant;
import java.util.UUID;

public record DocumentInfo(
        UUID id,
        UUID organizationId,
        String storageProvider,
        String bucketName,
        String objectKey,
        String originalFilename,
        String contentType,
        long sizeBytes,
        String sha256Checksum,
        ScanStatus scanStatus,
        UUID uploadedBy,
        Instant createdAt
) {
}
