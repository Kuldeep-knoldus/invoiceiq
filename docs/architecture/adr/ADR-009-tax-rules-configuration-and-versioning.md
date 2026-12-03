# ADR-009: Tax Rules Configuration and Versioning

- **Status:** Accepted
- **Date:** 2026-11-28
- **Deciders:** InvoiceIQ Product & Engineering

## Context
InvoiceIQ's MVP targets Indian GST invoices while maintaining an extensible design for other jurisdictions. Tax rates, thresholds, and validation rules change over time and must never be hardcoded or delegated to an LLM.

## Decision
Model tax rules as **versioned, effective-dated configuration data** executed by **deterministic application code**:
1. **Jurisdiction-agnostic schema:** Store `country_code`, `tax_scheme_code` (e.g., `IN_GST`), `tax_type_code` (e.g., `CGST`, `SGST`, `IGST`, `CESS`), `tax_rate`, `effective_from`, `effective_to`, `jurisdiction_code` (e.g., state/place-of-supply), `currency_code`, and `rounding_mode`.
2. **Deterministic validation:** All tax arithmetic (`BigDecimal` with currency-aware scale/rounding), subtotal/total reconciliation, and GSTIN/tax-ID format checks run in deterministic `validation` domain services.
3. **Rule versioning:** Each validation run records the `rule_set_version` and `tax_rule_id` evaluated so historical invoices remain explainable even after tax rates change.
4. **Compliance boundary:** MVP ships with configurable Indian GST demonstration rules; production tax compliance requires sign-off against authoritative GST notifications before marketing as compliant.

## Alternatives Considered
1. **Hardcoded GST percentages in Java `if/else` blocks:** Rejected; breaks historical invoice re-validation when rates change and blocks international expansion.
2. **LLM-evaluated tax correctness:** Rejected; LLMs are non-deterministic and prohibited from performing financial/tax arithmetic.

## Consequences
- **Positive:** Auditable, historical-safe tax validation; clean extension path for VAT/sales tax regimes.
- **Negative:** Requires seeding and maintaining versioned tax rule records via Liquibase changesets / admin configuration.
