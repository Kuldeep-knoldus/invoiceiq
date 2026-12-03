package com.nashtech.invoiceiq.invoice.api;

import com.nashtech.invoiceiq.common.api.PageResponse;
import com.nashtech.invoiceiq.invoice.application.InvoiceDetailView;
import com.nashtech.invoiceiq.invoice.application.InvoiceSearchFilter;
import com.nashtech.invoiceiq.invoice.application.InvoiceService;
import com.nashtech.invoiceiq.invoice.application.InvoiceSummaryView;
import com.nashtech.invoiceiq.invoice.application.InvoiceUploadResult;
import com.nashtech.invoiceiq.invoice.domain.InvoiceStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/invoices")
public class InvoiceController {

    private final InvoiceService invoiceService;

    public InvoiceController(InvoiceService invoiceService) {
        this.invoiceService = invoiceService;
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('ADMIN', 'USER')")
    public ResponseEntity<InvoiceUploadResult> uploadInvoice(
            @RequestPart("file") MultipartFile file,
            @RequestParam(required = false) UUID vendorId,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey
    ) {
        InvoiceUploadResult result = invoiceService.uploadInvoice(file, vendorId, idempotencyKey);
        HttpStatus status = result.deduplicated() ? HttpStatus.OK : HttpStatus.CREATED;
        return ResponseEntity.status(status).body(result);
    }

    @GetMapping
    public PageResponse<InvoiceSummaryView> listInvoices(
            @RequestParam(required = false) InvoiceStatus status,
            @RequestParam(required = false) UUID vendorId,
            @RequestParam(required = false) String invoiceNumber,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @PageableDefault(size = 20, sort = "createdAt") Pageable pageable
    ) {
        return PageResponse.from(invoiceService.listInvoices(
                new InvoiceSearchFilter(status, vendorId, invoiceNumber, fromDate, toDate),
                pageable
        ));
    }

    @GetMapping("/{invoiceId}")
    public InvoiceDetailView getInvoice(@PathVariable UUID invoiceId) {
        return invoiceService.getInvoice(invoiceId);
    }

    @GetMapping("/{invoiceId}/document")
    public ResponseEntity<byte[]> getInvoiceDocument(@PathVariable UUID invoiceId) {
        InvoiceService.InvoiceDocumentContent doc = invoiceService.getInvoiceDocument(invoiceId);
        MediaType mediaType;
        try {
            mediaType = MediaType.parseMediaType(doc.contentType());
        } catch (IllegalArgumentException ex) {
            mediaType = MediaType.APPLICATION_OCTET_STREAM;
        }
        ContentDisposition disposition = ContentDisposition.inline()
                .filename(doc.filename(), StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .contentType(mediaType)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(doc.content());
    }

    @PostMapping("/{invoiceId}/cancel")
    @PreAuthorize("hasAnyRole('ADMIN', 'USER')")
    public InvoiceSummaryView cancelInvoice(@PathVariable UUID invoiceId) {
        return invoiceService.cancelInvoice(invoiceId);
    }

    @PostMapping("/{invoiceId}/corrections")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'USER')")
    public InvoiceSummaryView correctInvoice(
            @PathVariable UUID invoiceId,
            @jakarta.validation.Valid @org.springframework.web.bind.annotation.RequestBody InvoiceCorrectionRequest request
    ) {
        return invoiceService.applyFieldCorrections(invoiceId, request);
    }
}
