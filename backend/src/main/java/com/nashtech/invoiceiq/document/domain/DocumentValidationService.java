package com.nashtech.invoiceiq.document.domain;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Pure domain validation for uploaded invoice documents per ADR-008
 * (PDF, JPEG, PNG; max 20 MB; extension, MIME type, and magic-byte verification).
 */
public final class DocumentValidationService {

    public static final long MAX_FILE_SIZE_BYTES = 20L * 1024L * 1024L;

    private static final Map<String, Set<String>> ALLOWED_EXTENSION_MIMES = Map.ofEntries(
            Map.entry("pdf", Set.of("application/pdf", "application/x-pdf", "application/octet-stream")),
            Map.entry("jpg", Set.of("image/jpeg")),
            Map.entry("jpeg", Set.of("image/jpeg")),
            Map.entry("png", Set.of("image/png")),
            Map.entry("webp", Set.of("image/webp")),
            Map.entry("gif", Set.of("image/gif")),
            Map.entry("bmp", Set.of("image/bmp", "image/x-ms-bmp")),
            Map.entry("tif", Set.of("image/tiff")),
            Map.entry("tiff", Set.of("image/tiff")),
            Map.entry("heic", Set.of("image/heic")),
            Map.entry("heif", Set.of("image/heif"))
    );

    private DocumentValidationService() {
    }

    public static ValidatedDocument validate(String originalFilename, String contentType, byte[] bytes) {
        if (bytes == null || bytes.length == 0) {
            throw new IllegalArgumentException("Uploaded file must not be empty");
        }
        if (bytes.length > MAX_FILE_SIZE_BYTES) {
            throw new IllegalArgumentException("Uploaded file exceeds maximum size of 20 MB");
        }

        String sanitizedFilename = sanitizeFilename(originalFilename);
        String extension = extractExtension(sanitizedFilename);
        Set<String> allowedMimes = ALLOWED_EXTENSION_MIMES.get(extension);
        if (allowedMimes == null) {
            throw new IllegalArgumentException("Unsupported file extension: " + extension);
        }

        String normalizedMime = contentType != null ? contentType.trim().toLowerCase(Locale.ROOT) : "";
        if (!allowedMimes.contains(normalizedMime)) {
            throw new IllegalArgumentException("Unsupported or mismatched content type: " + normalizedMime);
        }

        String verifiedMime = verifyMagicBytes(normalizedMime, bytes);
        return new ValidatedDocument(sanitizedFilename, verifiedMime, bytes.length, sha256Hex(bytes));
    }

    private static String sanitizeFilename(String originalFilename) {
        if (originalFilename == null || originalFilename.isBlank()) {
            throw new IllegalArgumentException("Filename is required");
        }
        if (originalFilename.contains("..")) {
            throw new IllegalArgumentException("Invalid filename");
        }
        String baseName = originalFilename.replace('\\', '/');
        int lastSlash = baseName.lastIndexOf('/');
        if (lastSlash >= 0) {
            baseName = baseName.substring(lastSlash + 1);
        }
        baseName = baseName.trim();
        if (baseName.isEmpty()) {
            throw new IllegalArgumentException("Invalid filename");
        }
        return baseName;
    }

    private static String extractExtension(String filename) {
        int dot = filename.lastIndexOf('.');
        if (dot <= 0 || dot == filename.length() - 1) {
            throw new IllegalArgumentException("File extension is required");
        }
        return filename.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private static String verifyMagicBytes(String mimeType, byte[] bytes) {
        if ("application/pdf".equals(mimeType)
                || "application/x-pdf".equals(mimeType)
                || "application/octet-stream".equals(mimeType)) {
            if (startsWith(bytes, "%PDF-".getBytes(StandardCharsets.US_ASCII))) {
                return "application/pdf";
            }
            throw new IllegalArgumentException("File signature does not match declared content type: " + mimeType);
        }

        if (mimeType.startsWith("image/")) {
            String detectedImageMime = detectImageMime(bytes);
            if (detectedImageMime != null) {
                return detectedImageMime;
            }
        }

        throw new IllegalArgumentException("File signature does not match declared content type: " + mimeType);
    }

    private static String detectImageMime(byte[] bytes) {
        if (bytes.length >= 3
                && (bytes[0] & 0xFF) == 0xFF
                && (bytes[1] & 0xFF) == 0xD8
                && (bytes[2] & 0xFF) == 0xFF) {
            return "image/jpeg";
        }
        if (startsWith(bytes, new byte[]{
                (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
        })) {
            return "image/png";
        }
        if (bytes.length >= 12
                && startsWith(bytes, "RIFF".getBytes(StandardCharsets.US_ASCII))
                && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P') {
            return "image/webp";
        }
        if (startsWith(bytes, "GIF87a".getBytes(StandardCharsets.US_ASCII))
                || startsWith(bytes, "GIF89a".getBytes(StandardCharsets.US_ASCII))) {
            return "image/gif";
        }
        if (bytes.length >= 2 && bytes[0] == 'B' && bytes[1] == 'M') {
            return "image/bmp";
        }
        if (startsWith(bytes, new byte[]{0x49, 0x49, 0x2A, 0x00})
                || startsWith(bytes, new byte[]{0x4D, 0x4D, 0x00, 0x2A})) {
            return "image/tiff";
        }
        if (bytes.length >= 12
                && bytes[4] == 'f' && bytes[5] == 't' && bytes[6] == 'y' && bytes[7] == 'p') {
            return "image/heic";
        }
        return null;
    }

    private static boolean startsWith(byte[] data, byte[] prefix) {
        if (data.length < prefix.length) {
            return false;
        }
        for (int i = 0; i < prefix.length; i++) {
            if (data[i] != prefix[i]) {
                return false;
            }
        }
        return true;
    }

    private static String sha256Hex(byte[] bytes) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(bytes));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    public record ValidatedDocument(
            String sanitizedFilename,
            String contentType,
            long sizeBytes,
            String sha256Checksum
    ) {
    }
}
