package com.nashtech.invoiceiq.invoice.infrastructure;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Generates a valid, self-contained PDF 1.4 invoice document without external dependencies.
 */
public final class InvoicePdfGenerator {

    private InvoicePdfGenerator() {
    }

    public record PdfInvoiceData(
            String invoiceNumber,
            String poNumber,
            String organizationName,
            String vendorName,
            String currencyCode,
            LocalDate invoiceDate,
            LocalDate dueDate,
            BigDecimal totalAmount,
            List<PdfLineItem> lines
    ) {
    }

    public record PdfLineItem(
            int lineNumber,
            String description,
            BigDecimal quantity,
            BigDecimal unitPrice,
            BigDecimal lineTotal
    ) {
    }

    public static byte[] generate(PdfInvoiceData data) {
        String content = buildContentStream(data);
        byte[] contentBytes = content.getBytes(StandardCharsets.US_ASCII);

        List<String> objects = List.of(
                "1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n",
                "2 0 obj\n<< /Type /Pages /Kids [3 0 R] /Count 1 >>\nendobj\n",
                "3 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] "
                        + "/Resources << /Font << /F1 4 0 R /F2 5 0 R >> >> /Contents 6 0 R >>\nendobj\n",
                "4 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>\nendobj\n",
                "5 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold >>\nendobj\n",
                "6 0 obj\n<< /Length " + contentBytes.length + " >>\nstream\n"
                        + content + "endstream\nendobj\n"
        );

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        writeAscii(out, "%PDF-1.4\n");

        List<Integer> offsets = new ArrayList<>(objects.size() + 1);
        offsets.add(0);
        for (String obj : objects) {
            offsets.add(out.size());
            writeAscii(out, obj);
        }

        int xrefStart = out.size();
        writeAscii(out, "xref\n0 " + (objects.size() + 1) + "\n");
        writeAscii(out, "0000000000 65535 f \n");
        for (int i = 1; i < offsets.size(); i++) {
            writeAscii(out, String.format(Locale.ROOT, "%010d", offsets.get(i)) + " 00000 n \n");
        }
        writeAscii(out, "trailer\n<< /Size " + (objects.size() + 1) + " /Root 1 0 R >>\n");
        writeAscii(out, "startxref\n" + xrefStart + "\n%%EOF\n");
        return out.toByteArray();
    }

    private static String buildContentStream(PdfInvoiceData data) {
        StringBuilder sb = new StringBuilder();
        int y = 740;

        appendText(sb, "F2", 20, 50, y, "INVOICE");
        appendText(sb, "F1", 10, 420, y, "Status: NEEDS_REVIEW");
        y -= 24;

        appendText(sb, "F2", 11, 50, y, "Invoice #: " + safe(data.invoiceNumber()));
        appendText(sb, "F1", 10, 360, y, "Invoice Date: " + (data.invoiceDate() != null ? data.invoiceDate() : "-"));
        y -= 16;

        appendText(sb, "F1", 10, 50, y, "Purchase Order #: " + safe(data.poNumber()));
        appendText(sb, "F1", 10, 360, y, "Due Date: " + (data.dueDate() != null ? data.dueDate() : "-"));
        y -= 24;

        appendText(sb, "F2", 10, 50, y, "Bill To: " + safe(data.organizationName()));
        appendText(sb, "F2", 10, 320, y, "Vendor: " + safe(data.vendorName()));
        y -= 24;

        appendLine(sb, 50, y, 562, y);
        y -= 16;
        appendText(sb, "F2", 10, 50, y, "#");
        appendText(sb, "F2", 10, 80, y, "Description");
        appendText(sb, "F2", 10, 340, y, "Qty");
        appendText(sb, "F2", 10, 410, y, "Unit Price");
        appendText(sb, "F2", 10, 490, y, "Line Total");
        y -= 8;
        appendLine(sb, 50, y, 562, y);
        y -= 16;

        if (data.lines() != null) {
            for (PdfLineItem line : data.lines()) {
                if (y < 100) {
                    break;
                }
                appendText(sb, "F1", 10, 50, y, String.valueOf(line.lineNumber()));
                appendText(sb, "F1", 10, 80, y, truncate(safe(line.description()), 42));
                appendText(sb, "F1", 10, 340, y, formatDecimal(line.quantity()));
                appendText(sb, "F1", 10, 410, y, formatDecimal(line.unitPrice()));
                appendText(sb, "F1", 10, 490, y, formatDecimal(line.lineTotal()));
                y -= 16;
            }
        }

        y -= 10;
        appendLine(sb, 50, y, 562, y);
        y -= 20;
        appendText(
                sb,
                "F2",
                12,
                370,
                y,
                "Total (" + safe(data.currencyCode()) + "): " + formatDecimal(data.totalAmount())
        );

        return sb.toString();
    }

    private static void appendText(StringBuilder sb, String font, int size, int x, int y, String text) {
        sb.append("BT /").append(font).append(' ').append(size).append(" Tf ")
                .append(x).append(' ').append(y).append(" Td (")
                .append(escapePdf(text)).append(") Tj ET\n");
    }

    private static void appendLine(StringBuilder sb, int x1, int y1, int x2, int y2) {
        sb.append(x1).append(' ').append(y1).append(" m ")
                .append(x2).append(' ').append(y2).append(" l S\n");
    }

    private static String escapePdf(String raw) {
        StringBuilder out = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c == '\\' || c == '(' || c == ')') {
                out.append('\\').append(c);
            } else if (c >= 32 && c <= 126) {
                out.append(c);
            } else {
                out.append(' ');
            }
        }
        return out.toString();
    }

    private static String safe(String value) {
        return value != null ? value.trim() : "-";
    }

    private static String truncate(String value, int maxLen) {
        return value.length() <= maxLen ? value : value.substring(0, maxLen - 3) + "...";
    }

    private static String formatDecimal(BigDecimal value) {
        return value != null ? value.setScale(2, RoundingMode.HALF_UP).toPlainString() : "0.00";
    }

    private static void writeAscii(ByteArrayOutputStream out, String text) {
        out.writeBytes(text.getBytes(StandardCharsets.US_ASCII));
    }
}
