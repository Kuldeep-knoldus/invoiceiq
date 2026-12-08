import { ChangeDetectionStrategy, Component, computed, signal } from '@angular/core';
import { DataTableComponent } from '../../shared/components/data-table/data-table.component';
import { ModalComponent } from '../../shared/components/modal/modal.component';

interface CapabilityTrack {
  name: string;
  badge: string;
  badgeClass: string;
  detail: string;
}

interface FlowNode {
  step: string;
  owner: string;
  icon: string;
  title: string;
  caption: string;
  accentClass: string;
}

interface BusinessValueCard {
  icon: string;
  label: string;
  headline: string;
  points: string[];
}

type TechCategory = 'All' | 'Backend & Scheduler' | 'AI & Rules' | 'Data & Security' | 'Frontend & QA';

interface TechStackItem {
  id: string;
  name: string;
  category: Exclude<TechCategory, 'All'>;
  badge: string;
  role: string;
  integration: string;
}

interface FutureTechItem {
  name: string;
  stage: string;
  role: string;
  howUsed: string;
}

interface FutureFeatureItem {
  title: string;
  priority: string;
  syncTarget: string;
  outcome: string;
}

@Component({
  selector: 'app-platform-overview',
  standalone: true,
  imports: [DataTableComponent, ModalComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="flex flex-col gap-4">
      <!-- 01. Executive Overview -->
      <section class="iq-card p-5 flex flex-col gap-4">
        <div class="flex justify-between items-start gap-4 flex-wrap">
          <div class="min-w-0 flex-1">
            <span
              class="inline-block font-mono text-[10px] uppercase tracking-wider px-2 py-0.5 rounded-md bg-emerald-500/15 text-emerald-700 font-semibold">
              InvoiceIQ · Platform Overview
            </span>

            <h1 class="m-0 mt-1.5 font-display text-[22px] font-bold tracking-tight">
              Intelligent invoice processing with financial control
            </h1>

            <p class="m-0 mt-1 text-xs text-on-surface-variant max-w-3xl leading-relaxed">
              A multi-tenant Accounts Payable platform that combines AI-powered document extraction with deterministic
              financial validation, controlled approvals, and an auditable invoice lifecycle.
            </p>
          </div>

          <div class="flex items-center gap-2 flex-wrap">
            <span
              class="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-emerald-500/12 text-emerald-700 text-xs font-semibold">
              <span class="w-2 h-2 rounded-full bg-emerald-500"></span>
              Core Platform Implemented
            </span>

            <span
              class="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-amber-100 text-amber-800 text-xs font-semibold">
              <span class="w-2 h-2 rounded-full bg-amber-500"></span>
              Cloud Deployment Planned
            </span>
          </div>
        </div>

        <div class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3">
          @for (track of capabilityTracks; track track.name) {
            <article class="rounded-xl bg-surface border border-outline-variant p-3 flex flex-col gap-1.5">
              <div class="flex items-center justify-between gap-2">
                <span class="text-xs font-semibold text-on-surface">
                  {{ track.name }}
                </span>

                <span
                  class="font-mono text-[10px] font-semibold px-1.5 py-0.5 rounded shrink-0"
                  [class]="track.badgeClass">
                  {{ track.badge }}
                </span>
              </div>

              <p class="m-0 text-[11px] text-on-surface-variant leading-snug">
                {{ track.detail }}
              </p>
            </article>
          }
        </div>

        <div class="flex items-center justify-between gap-2 flex-wrap pt-1">
          <span class="text-[10px] text-on-surface-variant"> Implementation baseline: 07 December 2026 </span>
          <span class="text-[10px] font-mono text-on-surface-variant">
            Java 21 · Spring Boot 4.2.0 · Angular 22.3.0 · PostgreSQL 18+
          </span>
        </div>
      </section>

      <!-- 02. Invoice Processing Workflow -->
      <section class="iq-card p-4 flex flex-col gap-3" aria-labelledby="flow-heading">
        <div class="flex items-center justify-between gap-2 flex-wrap">
          <div>
            <h2 id="flow-heading" class="m-0 font-display text-sm font-semibold">
              How an Invoice Moves From Upload to Approval
            </h2>

            <p class="m-0 text-[11px] text-on-surface-variant">
              AI extracts the information, application rules verify it, and authorized finance users handle exceptions
              and approval decisions.
            </p>
          </div>

          <span
            class="font-mono text-[10px] px-2 py-0.5 rounded bg-surface-low border border-outline-variant text-on-surface-variant">
            6 Stages · Auditable Workflow
          </span>
        </div>

        <div class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-6 gap-2.5">
          @for (node of flowNodes; track node.step; let last = $last) {
            <article class="rounded-xl border border-outline-variant bg-surface p-3 flex flex-col gap-2">
              <div class="flex items-center justify-between gap-1">
                <span class="font-mono text-[10px] font-semibold px-1.5 py-0.5 rounded" [class]="node.accentClass">
                  {{ node.step }} · {{ node.owner }}
                </span>

                <span class="material-symbols-outlined text-[17px] text-on-surface-variant" aria-hidden="true">
                  {{ node.icon }}
                </span>
              </div>

              <div class="text-xs font-semibold text-on-surface">
                {{ node.title }}
              </div>

              <div class="text-[11px] text-on-surface-variant leading-snug">
                {{ node.caption }}
              </div>
            </article>
          }
        </div>

        <p class="m-0 text-[10px] text-on-surface-variant">
          Approval is the final MVP workflow decision. InvoiceIQ does not initiate or execute bank payments.
        </p>
      </section>

      <!-- 03. Business Value -->
      <section class="grid grid-cols-1 lg:grid-cols-3 gap-3" aria-label="Product value">
        @for (card of valueCards; track card.label) {
          <article class="iq-card p-4 flex flex-col gap-2.5">
            <div class="flex items-center gap-2">
              <div class="w-7 h-7 rounded-lg bg-emerald-500/12 text-emerald-700 flex items-center justify-center">
                <span class="material-symbols-outlined text-[17px]" aria-hidden="true">
                  {{ card.icon }}
                </span>
              </div>

              <span class="font-mono text-[11px] font-semibold uppercase text-emerald-700">
                {{ card.label }}
              </span>
            </div>

            <h2 class="m-0 font-display text-sm font-semibold text-on-surface">
              {{ card.headline }}
            </h2>

            <ul class="m-0 pl-4 flex flex-col gap-1.5 text-xs text-on-surface-variant leading-snug">
              @for (point of card.points; track point) {
                <li>{{ point }}</li>
              }
            </ul>
          </article>
        }
      </section>

      <!-- 04. Technology Stack -->
      <section class="iq-card p-4 flex flex-col gap-3" aria-labelledby="stack-heading">
        <div class="flex items-center justify-between gap-3 flex-wrap">
          <div>
            <h2 id="stack-heading" class="m-0 font-display text-sm font-semibold">
              Technology Stack &amp; Integration
              <span class="text-on-surface-variant font-normal"> ({{ techStack.length }} Components) </span>
            </h2>

            <p class="m-0 text-[11px] text-on-surface-variant">
              Technologies currently used in InvoiceIQ, their business purpose, and how they work together.
            </p>
          </div>

          <div class="flex items-center gap-1.5 flex-wrap">
            <button
              type="button"
              class="iq-btn iq-btn-secondary py-1 px-2.5 text-xs"
              aria-label="Open full technology integration details"
              (click)="techModalOpen.set(true)">
              <span class="material-symbols-outlined text-[16px]" aria-hidden="true"> table_view </span>
              <span>Detailed Integration</span>
            </button>
          </div>
        </div>

        <!-- Category Filters -->
        <div class="flex items-center gap-1.5 flex-wrap">
          @for (category of categories; track category) {
            <button
              type="button"
              class="px-2.5 py-1 rounded-lg text-xs font-medium cursor-pointer border transition-colors"
              [class.bg-primary]="selectedCategory() === category"
              [class.text-on-primary]="selectedCategory() === category"
              [class.border-primary]="selectedCategory() === category"
              [class.bg-surface-lowest]="selectedCategory() !== category"
              [class.text-on-surface-variant]="selectedCategory() !== category"
              [class.border-outline-variant]="selectedCategory() !== category"
              [attr.aria-pressed]="selectedCategory() === category"
              (click)="selectedCategory.set(category)">
              {{ category }}
            </button>
          }
        </div>

        <!-- Technology Cards -->
        <div class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-2.5">
          @for (item of filteredTechStack(); track item.id) {
            <article class="rounded-xl border border-outline-variant bg-surface p-3 flex flex-col gap-2">
              <div class="flex items-center justify-between gap-1.5 flex-wrap">
                <span
                  class="font-mono text-[10px] uppercase px-1.5 py-0.5 rounded bg-surface-container text-on-surface-variant">
                  {{ item.category }}
                </span>

                <span class="font-mono text-[10px] text-secondary font-semibold">
                  {{ item.badge }}
                </span>
              </div>

              <h3 class="m-0 text-xs font-semibold text-on-surface">
                {{ item.name }}
              </h3>

              <p class="m-0 text-[11px] text-on-surface-variant leading-relaxed">
                {{ item.role }}
              </p>
            </article>
          }
        </div>

        <div class="flex items-center justify-between gap-2 flex-wrap pt-1">
          <span class="text-[10px] text-on-surface-variant">
            Showing {{ filteredTechStack().length }} of {{ techStack.length }} components
          </span>

          <button
            type="button"
            class="text-xs text-secondary font-semibold hover:underline"
            (click)="selectedCategory.set('All')">
            Clear filters
          </button>
        </div>
      </section>

      <!-- 05. Infrastructure Roadmap -->
      <section class="iq-card p-0 overflow-hidden">
        <button
          type="button"
          class="w-full px-4 py-3 flex items-center justify-between gap-3 text-left bg-transparent border-0 cursor-pointer hover:bg-surface-low"
          [attr.aria-expanded]="techRoadmapOpen()"
          (click)="techRoadmapOpen.set(!techRoadmapOpen())">
          <div class="flex items-center gap-2.5 min-w-0">
            <span class="material-symbols-outlined text-[18px] text-secondary" aria-hidden="true"> cloud_upload </span>

            <span class="font-display text-xs font-semibold text-on-surface">
              Infrastructure &amp; Technology Roadmap
            </span>

            <span class="font-mono text-[10px] px-1.5 py-0.5 rounded bg-surface-container text-on-surface-variant">
              {{ futureTechStack.length }} items
            </span>
          </div>

          <span class="material-symbols-outlined text-[18px] text-on-surface-variant shrink-0">
            {{ techRoadmapOpen() ? 'expand_less' : 'expand_more' }}
          </span>
        </button>

        @if (techRoadmapOpen()) {
          <div
            class="px-4 pb-3.5 pt-3 border-t border-outline-variant grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-2.5">
            @for (tech of futureTechStack; track tech.name) {
              <article class="rounded-xl border border-outline-variant bg-surface p-3 flex flex-col gap-1.5">
                <div class="flex items-center justify-between gap-1.5">
                  <h3 class="m-0 text-xs font-semibold text-on-surface">
                    {{ tech.name }}
                  </h3>

                  <span class="font-mono text-[10px] px-1.5 py-0.5 rounded bg-amber-100 text-amber-800 shrink-0">
                    {{ tech.stage }}
                  </span>
                </div>

                <p class="m-0 text-[11px] text-on-surface leading-snug"><strong>Purpose:</strong> {{ tech.role }}</p>

                <p class="m-0 text-[11px] text-on-surface-variant leading-snug">
                  <strong>Integration:</strong> {{ tech.howUsed }}
                </p>
              </article>
            }
          </div>
        }
      </section>

      <!-- 07. Product Feature Roadmap -->
      <section class="iq-card p-0 overflow-hidden">
        <button
          type="button"
          class="w-full px-4 py-3 flex items-center justify-between gap-3 text-left bg-transparent border-0 cursor-pointer hover:bg-surface-low"
          [attr.aria-expanded]="featureRoadmapOpen()"
          (click)="featureRoadmapOpen.set(!featureRoadmapOpen())">
          <div class="flex items-center gap-2.5 min-w-0">
            <span class="material-symbols-outlined text-[18px] text-secondary" aria-hidden="true"> account_tree </span>

            <span class="font-display text-xs font-semibold text-on-surface"> Upcoming Product Capabilities </span>

            <span class="font-mono text-[10px] px-1.5 py-0.5 rounded bg-surface-container text-on-surface-variant">
              {{ futureFeatures.length }} items
            </span>
          </div>

          <span class="material-symbols-outlined text-[18px] text-on-surface-variant shrink-0">
            {{ featureRoadmapOpen() ? 'expand_less' : 'expand_more' }}
          </span>
        </button>

        @if (featureRoadmapOpen()) {
          <div
            class="px-4 pb-3.5 pt-3 border-t border-outline-variant grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-2.5">
            @for (feature of futureFeatures; track feature.title) {
              <article class="rounded-xl border border-outline-variant bg-surface p-3 flex flex-col gap-1.5">
                <div class="flex items-center justify-between gap-1.5">
                  <h3 class="m-0 text-xs font-semibold text-on-surface">
                    {{ feature.title }}
                  </h3>

                  <span
                    class="font-mono text-[10px] px-1.5 py-0.5 rounded bg-amber-100 text-amber-800 font-semibold shrink-0">
                    {{ feature.priority }}
                  </span>
                </div>

                <div class="font-mono text-[10px] text-on-surface-variant">Area: {{ feature.syncTarget }}</div>

                <p class="m-0 text-[11px] text-on-surface-variant leading-snug">
                  {{ feature.outcome }}
                </p>
              </article>
            }
          </div>
        }
      </section>

      <!-- 07. Detailed Technology Integration Modal -->
      @if (techModalOpen()) {
        <app-modal
          title="Technology Stack & Integration Details"
          subtitle="Technical implementation, architectural responsibilities, and integration details."
          maxWidthClass="max-w-6xl"
          (closed)="closeTechModal()">
          <!-- Modal Filters -->
          <div class="flex items-center gap-1.5 flex-wrap">
            @for (category of categories; track category) {
              <button
                type="button"
                class="px-2.5 py-1 rounded-lg text-xs font-medium cursor-pointer border transition-colors"
                [class.bg-primary]="selectedCategory() === category"
                [class.text-on-primary]="selectedCategory() === category"
                [class.border-primary]="selectedCategory() === category"
                [class.bg-surface-lowest]="selectedCategory() !== category"
                [class.text-on-surface-variant]="selectedCategory() !== category"
                [class.border-outline-variant]="selectedCategory() !== category"
                [attr.aria-pressed]="selectedCategory() === category"
                (click)="selectedCategory.set(category)">
                {{ category }}
              </button>
            }
          </div>

          <!-- Responsive Integration Table -->
          <app-data-table>
            <tr table-head>
              <th>Technology / Component</th>
              <th>Architecture Layer</th>
              <th>Business Role</th>
              <th>Technical Integration</th>
            </tr>
            <ng-container table-body>
              @for (item of filteredTechStack(); track item.id) {
                <tr>
                  <td class="align-top">
                    <div class="text-xs font-semibold text-on-surface">
                      {{ item.name }}
                    </div>
                    <div class="font-mono text-[10px] text-secondary font-medium mt-1">
                      {{ item.badge }}
                    </div>
                  </td>
                  <td class="align-top">
                    <span
                      class="font-mono text-[10px] px-1.5 py-0.5 rounded bg-surface-container text-on-surface-variant">
                      {{ item.category }}
                    </span>
                  </td>
                  <td class="align-top text-xs text-on-surface leading-relaxed">
                    {{ item.role }}
                  </td>
                  <td class="align-top text-xs text-on-surface-variant leading-relaxed">
                    {{ item.integration }}
                  </td>
                </tr>
              }
            </ng-container>
          </app-data-table>

          <div class="text-[10px] text-on-surface-variant">
            Displaying {{ filteredTechStack().length }} technology components. Version and implementation details should
            be verified against the project build files and current source code.
          </div>
        </app-modal>
      }
    </div>
  `,
})
export class PlatformOverviewComponent {
  // --------------------------------------------------
  // Category Filters & UI State
  // --------------------------------------------------

  readonly categories: TechCategory[] = [
    'All',
    'Backend & Scheduler',
    'AI & Rules',
    'Data & Security',
    'Frontend & QA',
  ];

  readonly selectedCategory = signal<TechCategory>('All');

  readonly techModalOpen = signal(false);

  readonly techRoadmapOpen = signal(false);

  readonly featureRoadmapOpen = signal(false);

  readonly filteredTechStack = computed(() => {
    const category = this.selectedCategory();

    return category === 'All' ? this.techStack : this.techStack.filter((item) => item.category === category);
  });

  closeTechModal(): void {
    this.techModalOpen.set(false);
  }

  // --------------------------------------------------
  // Executive Capability Summary
  // --------------------------------------------------

  readonly capabilityTracks: CapabilityTrack[] = [
    {
      name: 'Identity & Organization Management',
      badge: 'Implemented',
      badgeClass: 'bg-emerald-500/15 text-emerald-700',
      detail:
        'Secure authentication, organization switching, role-based access, tenant isolation, and vendor management.',
    },
    {
      name: 'Invoice Processing & AI',
      badge: 'Implemented',
      badgeClass: 'bg-emerald-500/15 text-emerald-700',
      detail:
        'Document upload, background processing, AI extraction, deterministic validation, and exception handling.',
    },
    {
      name: 'Approvals & Financial Reporting',
      badge: 'Implemented',
      badgeClass: 'bg-emerald-500/15 text-emerald-700',
      detail:
        'Purchase-order matching, approval workflows, audit history, notifications, dashboards, and Voice AI Agent.',
    },
    {
      name: 'Cloud & External Integrations',
      badge: 'Planned',
      badgeClass: 'bg-amber-100 text-amber-800',
      detail:
        'Managed cloud storage and deployment, email ingestion, enterprise identity, and additional integrations.',
    },
  ];

  // --------------------------------------------------
  // Invoice Processing Lifecycle
  // --------------------------------------------------

  readonly flowNodes: FlowNode[] = [
    {
      step: '01',
      owner: 'Finance User',
      icon: 'upload_file',
      title: 'Upload Invoice',
      caption: 'Upload a PDF, JPEG, or PNG. The application validates the document and stores its metadata.',
      accentClass: 'bg-slate-200 text-slate-800',
    },
    {
      step: '02',
      owner: 'Worker',
      icon: 'schedule',
      title: 'Background Processing',
      caption: 'A worker claims a durable processing job and manages retries, leases, and recovery.',
      accentClass: 'bg-slate-200 text-slate-800',
    },
    {
      step: '03',
      owner: 'Vertex AI',
      icon: 'auto_awesome',
      title: 'AI Extraction',
      caption: 'Gemini extracts vendor details, invoice information, tax components, and line items.',
      accentClass: 'bg-emerald-100 text-emerald-800',
    },
    {
      step: '04',
      owner: 'Rules Engine',
      icon: 'rule',
      title: 'Validate & Match',
      caption: 'Deterministic rules check invoice totals, GST, possible duplicates, and purchase-order matching.',
      accentClass: 'bg-emerald-100 text-emerald-800',
    },
    {
      step: '05',
      owner: 'Reviewer',
      icon: 'rate_review',
      title: 'Review Exceptions',
      caption: 'Finance users inspect the source document, correct extracted fields, and resolve discrepancies.',
      accentClass: 'bg-amber-100 text-amber-800',
    },
    {
      step: '06',
      owner: 'Approver',
      icon: 'verified_user',
      title: 'Approve & Record',
      caption: 'An authorized approver makes the decision. The action and its supporting history are audited.',
      accentClass: 'bg-emerald-100 text-emerald-800',
    },
  ];

  // --------------------------------------------------
  // Business Value
  // --------------------------------------------------

  readonly valueCards: BusinessValueCard[] = [
    {
      icon: 'inventory_2',
      label: 'What It Is',
      headline: 'A dedicated invoice-to-approval workspace',
      points: [
        'Converts uploaded vendor documents into structured invoice records.',
        'Supports organization-level access, vendor management, and purchase orders.',
        'Provides an invoice register, review workflow, and operational dashboard.',
      ],
    },
    {
      icon: 'settings_suggest',
      label: 'How It Works',
      headline: 'AI extraction backed by deterministic controls',
      points: [
        'AI extracts invoice information from documents using structured output.',
        'Application rules validate financial calculations, duplicates, and PO details.',
        'Authorized backend tools provide organization-scoped financial information.',
      ],
    },
    {
      icon: 'verified_user',
      label: 'Why It Matters',
      headline: 'Better visibility with controlled financial decisions',
      points: [
        'Reduces reliance on manual invoice data entry.',
        'Keeps approval authority and financial validation under application control.',
        'Maintains traceable records of corrections, decisions, and important changes.',
      ],
    },
  ];

  // --------------------------------------------------
  // Current Technology Stack
  // --------------------------------------------------

  readonly techStack: TechStackItem[] = [
    {
      id: 'java-spring',
      name: 'Java 21 & Spring Boot',
      category: 'Backend & Scheduler',
      badge: 'Java 21 LTS · Boot 4.2.0',
      role: 'Powers the core application, including invoice management, vendors, purchase orders, validation, approvals, and reporting.',
      integration:
        'Implemented as a modular monolith with 16 business modules and defined public facades. Spring MVC exposes REST APIs, Jakarta Validation handles request validation, and Spring Boot Actuator provides application health endpoints.',
    },
    {
      id: 'modular-architecture',
      name: 'Modular Monolith Architecture',
      category: 'Backend & Scheduler',
      badge: '16 Business Modules',
      role: 'Organizes the application around business capabilities without introducing the operational complexity of distributed microservices.',
      integration:
        'The modules cover identity, organization, vendor, document, invoice, purchaseorder, extraction, validation, duplicate, matching, approval, analytics, aiassistant, notification, audit, and orchestration. Each module has a defined responsibility and public contract.',
    },
    {
      id: 'spring-processing',
      name: 'Spring Scheduler & Durable Job Processing',
      category: 'Backend & Scheduler',
      badge: 'PostgreSQL · Retry · Leases',
      role: 'Processes invoices in the background so document extraction and validation do not block normal user requests.',
      integration:
        'InvoiceProcessingWorker coordinates durable PostgreSQL job records, concurrency-safe job claiming, leases, idempotent processing stages, retry backoff with jitter, and dead-letter routing. Processing includes extraction, validation, duplicate detection, and PO matching.',
    },
    {
      id: 'document-storage',
      name: 'Document Management & Storage Adapter',
      category: 'Backend & Scheduler',
      badge: '20 MB · PDF · JPEG · PNG',
      role: 'Validates uploaded invoice documents and maintains the original files for subsequent processing and review.',
      integration:
        'DocumentFacade manages document metadata and storage operations. File validation checks supported formats, MIME information, and signatures. LocalFileObjectStorageAdapter is currently active, while Google Cloud Storage is the planned cloud storage implementation.',
    },
    {
      id: 'approval-audit',
      name: 'Approval Workflow & Audit Trail',
      category: 'Backend & Scheduler',
      badge: 'Separation of Duties · Audit',
      role: 'Controls invoice approval responsibilities and maintains a traceable history of important financial workflow decisions.',
      integration:
        'ApprovalService manages policies, tasks, and decisions. Separation of duties prevents users from approving their own submitted invoices. An administrator override requires a mandatory reason and records APPROVAL_ADMIN_OVERRIDE. AuditFacade maintains append-oriented events with before-and-after JSON snapshots and correlation IDs.',
    },
    {
      id: 'vertex-gemini',
      name: 'Google Vertex AI & Gemini',
      category: 'AI & Rules',
      badge: 'Spring AI · asia-south1',
      role: 'Extracts structured information from invoices and supports natural-language questions about organizational spending.',
      integration:
        'ModelGateway isolates the application from its AI provider. The Gemini Vertex AI adapter uses structured output schemas, version-controlled prompts, retry and timeout handling, and test stubs. The selected provider and region follow ADR-004.',
    },
    {
      id: 'invoice-validation',
      name: 'Invoice Extraction & Validation Engines',
      category: 'AI & Rules',
      badge: 'AI Extraction · Deterministic Rules',
      role: 'Converts invoice documents into structured records and checks the extracted information before it enters the approval workflow.',
      integration:
        'The extraction module persists structured invoice payloads and extraction metadata. ValidationFacade runs deterministic checks for required fields, date ordering, currency consistency, arithmetic totals, and configured Indian GST components including CGST, SGST, IGST, and CESS.',
    },
    {
      id: 'duplicate-matching',
      name: 'Duplicate Detection & PO Matching',
      category: 'AI & Rules',
      badge: 'Exact · Fuzzy · Tolerance-based',
      role: 'Identifies potentially duplicated invoices and checks invoice details against the corresponding purchase order.',
      integration:
        'DuplicateDetectionFacade combines exact-key and fuzzy similarity checks without automatically deleting or rejecting candidate invoices. PoMatchingFacade compares vendor, currency, quantities, prices, taxes, and configured tolerances, with explainable header and line-item matching outcomes.',
    },
    {
      id: 'ai-assistant',
      name: 'Voice AI Agent & Financial Analytics',
      category: 'AI & Rules',
      badge: 'Voice STT/TTS · Charts · Date Parsing',
      role: 'Lets finance users converse by voice or text with an animated AI agent to query tenant-scoped invoice metrics, statuses, and date ranges.',
      integration:
        'AiAssistantService exposes allowlisted, read-only tools with intent-aware status filtering, natural-language date-range extraction, and deterministic fallback. The Angular VoiceAgentService uses browser-native Web Speech API (STT/TTS) alongside AgentAvatarComponent and interactive SVG Donut/Bar charts.',
    },
    {
      id: 'ai-cost-cache',
      name: 'AI Cost Cache (Checksum & Retry)',
      category: 'AI & Rules',
      badge: 'SHA-256 · 0-Token Reuse',
      role: 'Eliminates redundant Gemini API calls on retried jobs and duplicate document uploads.',
      integration:
        'ExtractionService reuses persisted extraction payloads for the same invoice on worker retries and matches existing SHA-256 document checksums within the same organization before invoking ModelGateway.',
    },
    {
      id: 'spring-security',
      name: 'Spring Security & RSA JWT',
      category: 'Data & Security',
      badge: '15-minute Access Tokens',
      role: 'Protects application access, enforces user permissions, and keeps financial information separated between organizations.',
      integration:
        'Application-issued asymmetric RSA JWTs provide authentication, with 15-minute access-token expiry and opaque refresh-token rotation persisted in PostgreSQL. The active organization is resolved through trusted authentication context, and tenant roles ADMIN, MANAGER, and USER are enforced through backend authorization policies.',
    },
    {
      id: 'postgres-liquibase',
      name: 'PostgreSQL 18 & Liquibase',
      category: 'Data & Security',
      badge: 'PostgreSQL 18+ · 6 Changesets',
      role: 'Stores organizational data, invoices, processing jobs, approvals, and audit history with controlled schema evolution.',
      integration:
        'Liquibase uses db.changelog-master.yaml, base.sql, and six incremental changesets to manage schema changes. Organization-scoped records use organization_id, composite relationships, and PostgreSQL Row-Level Security as defense in depth.',
    },
    {
      id: 'querydsl-persistence',
      name: 'Spring Data JPA, Hibernate & QueryDSL',
      category: 'Data & Security',
      badge: 'Jakarta-compatible QueryDSL',
      role: 'Provides database access, flexible invoice filtering, and reporting queries across the application.',
      integration:
        'Spring Data JPA and Hibernate manage persistence and standard repository operations. QueryDSL Jakarta Q-types support type-safe dynamic filters and projections. Repository queries preserve tenant boundaries, while Liquibase remains the source of truth for database schema changes.',
    },
    {
      id: 'angular-frontend',
      name: 'Angular 22 & TypeScript',
      category: 'Frontend & QA',
      badge: 'Angular 22.3.0 · OnPush',
      role: 'Provides the finance workspace for managing invoices, vendors, purchase orders, approvals, reports, and organization settings.',
      integration:
        'The standalone Angular application uses feature-based routes and components with reactive state management. Implemented screens cover authentication, dashboard, invoice details, approvals, vendors, purchase orders, Voice AI Agent, notifications, users, and organization settings.',
    },
    {
      id: 'frontend-tooling',
      name: 'RxJS, Tailwind CSS & Frontend Tooling',
      category: 'Frontend & QA',
      badge: 'Tailwind v4 · TypeScript',
      role: 'Supports responsive user experiences, asynchronous data flows, consistent styling, and maintainable frontend development.',
      integration:
        'Angular components consume backend REST APIs through centralized HTTP services and authentication handling. TypeScript and Prettier are part of the frontend engineering toolchain. Dependency versions follow the project-pinned package configuration.',
    },
    {
      id: 'backend-quality',
      name: 'JUnit 5, Mockito & Testcontainers',
      category: 'Frontend & QA',
      badge: '10/10 Unit Tests Passing',
      role: 'Checks business rules, invoice processing, security-sensitive workflows, and database interactions through automated testing.',
      integration:
        'JUnit 5 and Mockito cover unit-level behavior. MockMvc and Testcontainers PostgreSQL are used by five integration test suites covering authentication, tenant isolation, invoice processing, extraction, validation, purchase-order matching, approvals, analytics, and notifications. Docker is required to execute the Testcontainers suites.',
    },
    {
      id: 'build-quality',
      name: 'Gradle, SpotBugs & Docker',
      category: 'Frontend & QA',
      badge: 'Static Analysis · Containers',
      role: 'Provides repeatable backend builds, static code analysis, and container packaging for application deployment.',
      integration:
        'Gradle manages backend dependencies and build tasks. SpotBugs checks backend code quality, while Docker multi-stage builds package the application into deployment-ready containers. Container base images and dependency versions are maintained through project configuration.',
    },
  ];

  // --------------------------------------------------
  // Planned Infrastructure & Technology
  // --------------------------------------------------

  readonly futureTechStack: FutureTechItem[] = [
    {
      name: 'Google Cloud Storage',
      stage: 'Upcoming',
      role: 'Move invoice documents from local storage to private, managed cloud storage with controlled access.',
      howUsed:
        'Implement the Google Cloud Storage adapter behind the existing document storage abstraction. Use private buckets, least-privilege IAM, and short-lived signed URLs after backend authorization.',
    },
    {
      name: 'Cloud Run & Cloud SQL',
      stage: 'Upcoming',
      role: 'Provide managed cloud hosting for the application, background processing, and PostgreSQL database.',
      howUsed:
        'Deploy the API and invoice-processing worker as separate Cloud Run services or jobs. Use Cloud SQL for PostgreSQL with independent service accounts and scaling configurations.',
    },
    {
      name: 'Secret Manager & Workload Identity',
      stage: 'Upcoming',
      role: 'Manage application secrets and service authentication without embedding credentials in source code or container images.',
      howUsed:
        'Integrate Google Secret Manager for sensitive configuration and Workload Identity or service accounts for secure access to Google Cloud services.',
    },
    {
      name: 'Cloud Build & Artifact Registry',
      stage: 'Upcoming',
      role: 'Automate application builds, container publishing, and deployment workflows across environments.',
      howUsed:
        'Use Cloud Build or an approved CI pipeline to compile, test, scan, and publish immutable Docker images to Artifact Registry before deployment.',
    },
    {
      name: 'Cloud Logging & Monitoring',
      stage: 'Upcoming',
      role: 'Provide centralized visibility into API requests, background jobs, AI calls, application health, and processing failures.',
      howUsed:
        'Integrate Cloud Logging and Cloud Monitoring with correlation IDs and trace propagation across APIs, workers, database operations, and Vertex AI calls. Introduce OpenTelemetry where useful.',
    },
    {
      name: 'pgvector & Similarity Search',
      stage: 'Future',
      role: 'Improve similarity-based matching for invoices and vendor records when conventional duplicate-detection rules are insufficient.',
      howUsed:
        'Evaluate pgvector within the existing PostgreSQL platform for a specific retrieval or similarity use case. Introduce vector embeddings only when the business requirement and workload justify them.',
    },
    {
      name: 'Spring Batch',
      stage: 'Optional',
      role: 'Support batch workloads that require chunk processing, restartability, and execution tracking.',
      howUsed:
        'Introduce Spring Batch for suitable batch-oriented workloads. Retain the existing lightweight PostgreSQL job worker for individual invoice-processing workflows unless requirements justify a change.',
    },
    {
      name: 'Cloud Tasks / Pub/Sub',
      stage: 'Future',
      role: 'Provide additional managed task delivery or event distribution if the current database-backed processing mechanism becomes insufficient.',
      howUsed:
        'Evaluate Cloud Tasks for durable task delivery or Pub/Sub for event distribution. Introduce either only after identifying a concrete throughput or integration requirement.',
    },
    {
      name: 'Kafka / Redis',
      stage: 'Post-MVP',
      role: 'Provide additional messaging, distributed coordination, or caching capabilities if future workload requirements demand them.',
      howUsed:
        'Excluded from the initial MVP. Any introduction requires a demonstrated technical need, a documented Architecture Decision Record, and an approved implementation plan.',
    },
  ];

  // --------------------------------------------------
  // Planned Product Capabilities
  // --------------------------------------------------

  readonly futureFeatures: FutureFeatureItem[] = [
    {
      title: 'Email-Based Invoice Ingestion',
      priority: 'P1',
      syncTarget: 'Accounts Payable Mailbox',
      outcome:
        'Allow organizations to receive vendor invoices through a designated AP mailbox and bring them into the existing document-processing workflow.',
    },
    {
      title: 'Managed SSO & Identity Integration',
      priority: 'Post-MVP',
      syncTarget: 'Enterprise Identity Provider',
      outcome:
        'Support enterprise single sign-on and managed identity-provider integration beyond the current application-issued JWT authentication model.',
    },
    {
      title: 'Advanced Invoice Export',
      priority: 'P1',
      syncTarget: 'Reports & External Systems',
      outcome:
        'Allow authorized users to export invoice and reporting data with appropriate tenant-level permissions and audit records.',
    },
    {
      title: 'Multi-PO Matching & Credit Notes',
      priority: 'P1',
      syncTarget: 'Purchase Orders & Invoice Matching',
      outcome:
        'Extend the current single-PO matching workflow to support invoices associated with multiple purchase orders and credit-note scenarios.',
    },
    {
      title: 'Additional Country & Tax Support',
      priority: 'Future',
      syncTarget: 'Jurisdiction-specific Tax Rules',
      outcome:
        'Extend the existing tax configuration model to support additional countries, tax schemes, currencies, and jurisdiction-specific invoice requirements after appropriate implementation and review.',
    },
    {
      title: 'Server-Side Multimodal Voice & Tool Expansion',
      priority: 'Future',
      syncTarget: 'IQ AI Agent & Vendor/PO Tools',
      outcome:
        'Add optional Gemini multimodal audio transcription for cross-browser voice support alongside read-only vendor and purchase-order agentic lookup tools.',
    },
    {
      title: 'Advanced Invoice Similarity',
      priority: 'Future',
      syncTarget: 'Duplicate Detection & Retrieval',
      outcome:
        'Explore embedding-based similarity matching to complement existing exact-key and fuzzy duplicate detection when additional retrieval capabilities are justified.',
    },
  ];
}
