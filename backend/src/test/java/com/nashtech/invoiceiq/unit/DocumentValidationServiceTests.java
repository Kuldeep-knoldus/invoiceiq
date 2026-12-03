package com.nashtech.invoiceiq.unit;

import com.nashtech.invoiceiq.document.domain.DocumentValidationService;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DocumentValidationServiceTests {

    @Test
    void acceptsValidPdfAndRejectsSpoofedOrInvalidFiles() {
        byte[] validPdf = "%PDF-1.7\n1 0 obj\n<<>>\nendobj\n".getBytes(StandardCharsets.US_ASCII);
        DocumentValidationService.ValidatedDocument validated =
                DocumentValidationService.validate("invoice-001.pdf", "application/pdf", validPdf);

        assertThat(validated.sanitizedFilename()).isEqualTo("invoice-001.pdf");
        assertThat(validated.sizeBytes()).isEqualTo(validPdf.length);
        assertThat(validated.sha256Checksum()).hasSize(64);

        byte[] spoofedPdf = "NOT_A_PDF_HEADER".getBytes(StandardCharsets.US_ASCII);
        assertThatThrownBy(() -> DocumentValidationService.validate("fake.pdf", "application/pdf", spoofedPdf))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("signature");

        assertThatThrownBy(() -> DocumentValidationService.validate("../evil.pdf", "application/pdf", validPdf))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Invalid filename");

        assertThatThrownBy(() -> DocumentValidationService.validate("empty.pdf", "application/pdf", new byte[0]))
                .isInstanceOf(IllegalArgumentException.class);

        byte[] jpegBytes = new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00, 0x10};
        DocumentValidationService.ValidatedDocument misnamedImage =
                DocumentValidationService.validate("OIF.png", "image/png", jpegBytes);
        assertThat(misnamedImage.contentType()).isEqualTo("image/jpeg");

        byte[] webpBytes = new byte[]{'R', 'I', 'F', 'F', 0x24, 0x00, 0x00, 0x00, 'W', 'E', 'B', 'P'};
        DocumentValidationService.ValidatedDocument webpDoc =
                DocumentValidationService.validate("OIF.png", "image/png", webpBytes);
        assertThat(webpDoc.contentType()).isEqualTo("image/webp");

        byte[] gifBytes = "GIF89a\u0001\u0000\u0001\u0000".getBytes(StandardCharsets.US_ASCII);
        assertThat(DocumentValidationService.validate("scan.gif", "image/gif", gifBytes).contentType())
                .isEqualTo("image/gif");
    }
}
