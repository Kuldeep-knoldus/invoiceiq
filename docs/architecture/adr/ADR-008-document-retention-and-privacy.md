# ADR-008: Document Retention, Upload Limits, and Privacy

- **Status:** Accepted
- **Date:** 2026-11-28
- **Deciders:** InvoiceIQ Product & Engineering

## Context
Invoice documents contain financial records, tax identifiers, and personal data (names, emails, addresses). Unbounded uploads risk DoS/parser bombs and excessive LLM token costs, while unclear retention risks non-compliance or accidental deletion of audit evidence.

## Decision
Enforce explicit MVP upload, retention, and privacy controls:
1. **Upload limits:** Supported formats are PDF, JPEG, and PNG. Maximum file size **20 MB**; maximum **25 pages** per PDF; English-language and Indian GST invoices for MVP. Validate extension, MIME type, magic bytes/signature, and PDF page count before processing.
2. **Document cardinality:** Single primary source document per invoice in MVP (supporting attachments deferred to post-MVP). Original files are immutable once uploaded; replacements create a new document version and audit event.
3. **Retention:** Default **7-year** retention for invoices, source documents, and audit records (configurable per organization policy, aligned with typical statutory financial recordkeeping). Deletion requests are handled via controlled archival/anonymization workflows rather than hard deletes.
4. **LLM data minimization:** Send only the authorized document/extracted text needed for the task; never mix multiple tenants in a single prompt context; redact secrets and avoid logging raw document text or PII in application logs.

## Alternatives Considered
1. **Unbounded uploads or 5-year default:** Rejected; 20 MB / 25 pages safely covers standard multi-page B2B invoices without inviting abuse, and 7 years is a safer statutory default.

## Consequences
- **Positive:** Predictable Cloud Storage and Vertex AI costs, protection against oversized/malicious uploads, clear compliance posture.
- **Negative:** Organizations requiring longer/shorter retention or non-English/multi-attachment invoices must configure org policy or wait for post-MVP enhancements.
