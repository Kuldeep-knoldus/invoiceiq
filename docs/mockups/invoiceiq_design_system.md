---
name: "InvoiceIQ Coastal Ledger"
description: "A crisp, high-density operational design system for InvoiceIQ's multi-tenant Accounts Payable platform, pairing deep sea teal with Swiss-precision typography and tonal surface hierarchy."
---

## Overview

InvoiceIQ is an assistive, audit-ready Accounts Payable platform built for finance operators, reviewers, and approvers managing high-volume vendor invoices. The visual language is **Coastal Ledger**: calm, high-clarity, and grounded in Swiss-precision typographic hierarchy rather than decorative SaaS chrome.

Surfaces rely on subtle tonal layering (`surface` to `surface-container-lowest`) with soft 12px card radii and crisp hairline dividers inside data tables, keeping focus on extracted figures, validation exceptions, and purchase-order match status without visual fatigue.

## Colors

The palette pairs a deep sea teal **Primary** (`#004549` / `#0F5E63`) for primary actions, active navigation, and verified states with a warm rust **Secondary** (`#AC3400`) reserved for attention-drawing exception badges and review prompts. Semantic status tokens (`success`, `warning`, `error`, `info`) communicate lifecycle states and validation outcomes strictly in combination with text labels and icons.

```yaml
colors:
  success: "#166534"
  on-success: "#FFFFFF"
  success-container: "#DCFCE7"
  on-success-container: "#14532D"
  warning: "#B45309"
  on-warning: "#FFFFFF"
  warning-container: "#FEF3C7"
  on-warning-container: "#78350F"
  info: "#0369A1"
  on-info: "#FFFFFF"
  info-container: "#E0F2FE"
  on-info-container: "#0C4A6E"
  light:
    primary: "#004549"
    on-primary: "#FFFFFF"
    primary-container: "#0F5E63"
    on-primary-container: "#92D5DA"
    secondary: "#AC3400"
    on-secondary: "#FFFFFF"
    secondary-container: "#FD6B36"
    on-secondary-container: "#5D1900"
    tertiary: "#5E330F"
    on-tertiary: "#FFFFFF"
    tertiary-container: "#7A4924"
    on-tertiary-container: "#FFBB8D"
    error: "#BA1A1A"
    on-error: "#FFFFFF"
    error-container: "#FFDAD6"
    on-error-container: "#93000A"
    background: "#F4F9F9"
    on-background: "#191C1C"
    surface: "#F4F9F9"
    surface-dim: "#D8DADA"
    surface-bright: "#F8FAF9"
    surface-container-lowest: "#FFFFFF"
    surface-container-low: "#EDF3F3"
    surface-container: "#E6EEEE"
    surface-container-high: "#DEE7E7"
    surface-container-highest: "#D5DFDF"
    on-surface: "#191C1C"
    surface-variant: "#DBE4E5"
    on-surface-variant: "#3F4849"
    outline: "#6F7979"
    outline-variant: "#BFC8C9"
    inverse-surface: "#2E3131"
    inverse-on-surface: "#EFF1F1"
    inverse-primary: "#8FD2D7"
    shadow: "#000000"
    scrim: "#000000"
  dark:
    primary: "#8FD2D7"
    on-primary: "#00363A"
    primary-container: "#0F5E63"
    on-primary-container: "#92D5DA"
    secondary: "#FFB59D"
    on-secondary: "#5D1800"
    secondary-container: "#B43700"
    on-secondary-container: "#FFD8CC"
    tertiary: "#FBB88A"
    on-tertiary: "#4E2603"
    tertiary-container: "#7A4924"
    on-tertiary-container: "#FFBB8D"
    error: "#FFB4AB"
    on-error: "#690005"
    error-container: "#93000A"
    on-error-container: "#FFDAD6"
    background: "#111414"
    on-background: "#E1E3E3"
    surface: "#111414"
    surface-dim: "#111414"
    surface-bright: "#363A3A"
    surface-container-lowest: "#0B0F0F"
    surface-container-low: "#191C1C"
    surface-container: "#1D2020"
    surface-container-high: "#272B2B"
    surface-container-highest: "#323536"
    on-surface: "#E1E3E3"
    surface-variant: "#3F4849"
    on-surface-variant: "#BFC8C9"
    outline: "#899393"
    outline-variant: "#3F4849"
    inverse-surface: "#E1E3E3"
    inverse-on-surface: "#2E3131"
    inverse-primary: "#1F686D"
    shadow: "#000000"
    scrim: "#000000"
```

## Typography

**Swiss Precision** pairs **Space Grotesk** for page titles and KPI figures with **IBM Plex Sans** for dense table rows, form labels, and operational copy, and **IBM Plex Mono** for invoice numbers, GSTINs, PO references, and tabular currency amounts. All numerical columns and KPI totals must use `tabular-nums` so digits align vertically across rows.

```yaml
typography:
  display-lg:
    fontFamily: "Space Grotesk"
    fontSize: 40px
    fontWeight: 600
    lineHeight: 48px
    letterSpacing: -0.75px
  display-lg-mobile:
    fontFamily: "Space Grotesk"
    fontSize: 28px
    fontWeight: 600
    lineHeight: 34px
    letterSpacing: -0.5px
  headline-lg:
    fontFamily: "Space Grotesk"
    fontSize: 28px
    fontWeight: 600
    lineHeight: 34px
    letterSpacing: -0.5px
  headline-md:
    fontFamily: "Space Grotesk"
    fontSize: 22px
    fontWeight: 600
    lineHeight: 28px
    letterSpacing: -0.25px
  title-lg:
    fontFamily: "IBM Plex Sans"
    fontSize: 16px
    fontWeight: 600
    lineHeight: 24px
    letterSpacing: 0px
  title-md:
    fontFamily: "IBM Plex Sans"
    fontSize: 14px
    fontWeight: 600
    lineHeight: 20px
    letterSpacing: 0px
  body-lg:
    fontFamily: "IBM Plex Sans"
    fontSize: 15px
    fontWeight: 400
    lineHeight: 22px
    letterSpacing: 0px
  body-md:
    fontFamily: "IBM Plex Sans"
    fontSize: 13px
    fontWeight: 400
    lineHeight: 20px
    letterSpacing: 0px
  body-sm:
    fontFamily: "IBM Plex Sans"
    fontSize: 12px
    fontWeight: 400
    lineHeight: 16px
    letterSpacing: 0.1px
  label-lg:
    fontFamily: "IBM Plex Sans"
    fontSize: 13px
    fontWeight: 500
    lineHeight: 18px
    letterSpacing: 0.1px
  label-md:
    fontFamily: "IBM Plex Sans"
    fontSize: 12px
    fontWeight: 500
    lineHeight: 16px
    letterSpacing: 0.2px
  label-sm:
    fontFamily: "IBM Plex Sans"
    fontSize: 11px
    fontWeight: 500
    lineHeight: 14px
    letterSpacing: 0.3px
  mono-md:
    fontFamily: "IBM Plex Mono"
    fontSize: 13px
    fontWeight: 500
    lineHeight: 20px
    letterSpacing: 0px
  mono-sm:
    fontFamily: "IBM Plex Mono"
    fontSize: 12px
    fontWeight: 400
    lineHeight: 16px
    letterSpacing: 0px
```

## Layout & Spacing

Desktop screens use a persistent **240px left sidebar rail** paired with a fluid main workspace (`max-w-[1440px]`). The base spacing unit is **4px**, with a **High-Density Ledger** rhythm: 40px–44px table row heights, 16px card gaps, and 24px section spacing so finance operators can scan 10+ invoice rows above the fold. On tablet and mobile viewports, the sidebar collapses into a top drawer toggle and multi-column KPI strips stack cleanly.

```yaml
spacing:
  gutter-xs: 4px
  gutter-sm: 8px
  gutter-md: 16px
  gutter-lg: 24px
  gutter-xl: 32px
  section: 24px
  page-margin: 24px
```

## Elevation & Depth

InvoiceIQ uses **tonal surface steps** instead of drop shadows. The page canvas sits on `surface` (`#F4F9F9`), sidebar and secondary panels sit on `surface-container-low` (`#EDF3F3`), and primary KPI cards and the invoice register sit on `surface-container-lowest` (`#FFFFFF`) with a subtle 1px `outline-variant` ring on hover. Slide-over inspectors and modals use `surface-container-lowest` with a crisp `outline-variant` border and a subtle backdrop scrim.

## Shapes

Cards and register containers use a soft **12px** (`md`) corner radius. Interactive buttons, inputs, and filter chips use **8px** (`DEFAULT`) for tactile precision. Lifecycle status badges and duplicate warning pills use **9999px** (`full`) so they read distinctly from rectangular action buttons.

```yaml
rounded:
  sm: 4px
  DEFAULT: 8px
  md: 12px
  lg: 16px
  xl: 24px
  full: 9999px
```

## Motion & Micro-interaction

Motion is crisp and functional. Hover states, filter chip toggles, and table row highlights resolve within `120ms`. Slide-over inspector drawers enter over `220ms` with a decelerating curve and exit over `150ms`. Loading skeletons pulse gently only while an invoice is in `QUEUED`, `PROCESSING`, or `VALIDATING` state; nothing animates decoratively.

```yaml
motion:
  state-change:
    duration: 120ms
    delay: 0ms
    timingFunction: ease-out
  surface-enter:
    duration: 220ms
    delay: 0ms
    timingFunction: cubic-bezier(0.2, 0, 0, 1)
  surface-exit:
    duration: 150ms
    delay: 0ms
    timingFunction: cubic-bezier(0.3, 0, 1, 1)
```

## Voice & Content Strategy

- **Tone:** Direct, factual, and audit-ready. Never use marketing buzzwords or speculative AI phrasing ("AI magically found"). Prefer evidence-linked phrasing ("Extracted from page 1", "2 validation warnings", "Exact duplicate of INV-2026-0412").
- **Capitalisation:** Sentence case for headings, buttons, and table headers; uppercase monospace only for lifecycle state enums when referenced as system codes or GSTINs.
- **Terminology:** Always use *Invoice*, *Vendor*, *Purchase Order (PO)*, *Exception*, *Duplicate Warning*, and *Approval*.
- **Button labels:** Verb-led outcomes (`Upload Invoice`, `Review Exceptions`, `Retry Extraction`, `Export Register`).
- **Numbers & Dates:** Format Indian Rupee amounts with `INR` / `₹` and Indian numbering commas (`₹1,42,850.00`), dates as `DD MMM YYYY` (`24 Nov 2026`), and always display the active date range and currency context alongside aggregate totals.

## Components

Component implementations live as individual HTML sticker sheet files in
`components/`. Each file contains the canonical, styled HTML components with
`<!-- COMPONENT: name -->` comment markers. Read each file before use.

- **Badge** → `@components/badge.html` — `badge-numeric`, `badge-dot`
- **Button** → `@components/button.html` — `button-primary`, `button-icon`, `button-with-icon`
- **Card** → `@components/card.html` — `card-elevated`, `card-action`, `card-interactive`, `card-interactive-2`
- **Searchbar** → `@components/searchbar.html` — `searchbar-standard`, `searchbar-with-suggestions`
- **Table** → `@components/table.html` — `table-standard`, `table-interactive`, `table-selectable`
