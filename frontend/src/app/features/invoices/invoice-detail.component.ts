import { JsonPipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, OnDestroy, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule, NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { extractApiErrorMessage } from '../../core/api/api-error.util';
import {
  InvoiceDetail,
  InvoiceExtractionSummary,
  MatchResult,
  PageResponse,
  PurchaseOrder,
} from '../../core/api/api.models';
import { AuthService } from '../../core/auth/auth.service';
import { FieldErrorComponent } from '../../shared/components/field-error/field-error.component';
import { MoneyDisplayComponent } from '../../shared/components/money-display/money-display.component';
import { StatusBadgeComponent } from '../../shared/components/status-badge/status-badge.component';

@Component({
  selector: 'app-invoice-detail',
  standalone: true,
  imports: [RouterLink, FormsModule, ReactiveFormsModule, JsonPipe, StatusBadgeComponent, MoneyDisplayComponent, FieldErrorComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="flex flex-col gap-4">
      <div class="flex justify-between items-center gap-2">
        <a routerLink="/dashboard" class="iq-btn iq-btn-secondary no-underline">
          <span class="material-symbols-outlined" aria-hidden="true">arrow_back</span>
          <span>Back to Register</span>
        </a>
        <button type="button" class="iq-btn iq-btn-secondary" (click)="loadInvoice()">
          <span class="material-symbols-outlined text-[18px]" aria-hidden="true">refresh</span>
          <span>Refresh</span>
        </button>
      </div>

      @if (errorMessage()) {
        <div class="iq-alert-error">{{ errorMessage() }}</div>
      }
      @if (feedbackMessage()) {
        <div class="iq-card bg-info-container text-on-info-container">{{ feedbackMessage() }}</div>
      }

      @if (invoice(); as inv) {
        <header class="iq-card flex flex-wrap justify-between items-center gap-4">
          <div>
            <div class="flex items-center gap-3">
              <h1 class="m-0 font-display text-[22px] font-semibold">{{ inv.invoiceNumber || 'Unnumbered Invoice' }}</h1>
              <app-status-badge [status]="inv.status" />
            </div>
            <p class="m-0 mt-1 font-mono text-xs text-on-surface-variant">
              Document: {{ inv.originalFilename }} · {{ (inv.sizeBytes / 1024).toFixed(1) }} KB · v{{ inv.version }}
            </p>
          </div>
          <div class="flex gap-2">
            @if (canReviewOrOperate() && inv.status === 'READY_FOR_APPROVAL') {
              <button type="button" class="iq-btn iq-btn-primary" (click)="submitForApproval()">
                Submit for Approval
              </button>
            }
            @if (canOperate() && inv.status !== 'APPROVED' && inv.status !== 'REJECTED' && inv.status !== 'CANCELLED') {
              <button type="button" class="iq-btn iq-btn-danger" (click)="cancelInvoice()">
                Cancel Invoice
              </button>
            }
          </div>
        </header>

        <div class="grid grid-cols-1 md:grid-cols-2 gap-4">
          <section class="iq-card">
            <h2 class="m-0 mb-3 font-display text-base font-semibold">Header Summary</h2>
            <dl class="m-0 grid gap-2">
              <div class="flex justify-between pb-1.5 border-b border-outline-variant/40">
                <dt class="text-on-surface-variant">Currency</dt>
                <dd class="m-0 font-medium font-mono">{{ inv.currencyCode }}</dd>
              </div>
              <div class="flex justify-between pb-1.5 border-b border-outline-variant/40">
                <dt class="text-on-surface-variant">Total Amount</dt>
                <dd class="m-0 font-medium"><app-money-display [amount]="inv.totalAmount" [currencyCode]="inv.currencyCode" /></dd>
              </div>
              <div class="flex justify-between pb-1.5 border-b border-outline-variant/40">
                <dt class="text-on-surface-variant">Invoice Date</dt>
                <dd class="m-0 font-medium">{{ inv.invoiceDate || '—' }}</dd>
              </div>
              <div class="flex justify-between pb-1.5 border-b border-outline-variant/40">
                <dt class="text-on-surface-variant">Due Date</dt>
                <dd class="m-0 font-medium">{{ inv.dueDate || '—' }}</dd>
              </div>
              <div class="flex justify-between pb-1.5 border-b border-outline-variant/40">
                <dt class="text-on-surface-variant">Scan Status</dt>
                <dd class="m-0 font-medium font-mono">{{ inv.documentScanStatus }}</dd>
              </div>
            </dl>
          </section>

          <section class="iq-card">
            <h2 class="m-0 mb-3 font-display text-base font-semibold">Purchase Order Matching</h2>
            @if (canReviewOrOperate()) {
              <div class="flex gap-2">
                <select class="iq-select" [(ngModel)]="selectedPoId">
                  <option value="">Select Purchase Order...</option>
                  @for (po of purchaseOrders(); track po.id) {
                    <option [value]="po.id">{{ po.poNumber }} ({{ po.currencyCode }} {{ po.totalAmount }})</option>
                  }
                </select>
                <button type="button" class="iq-btn iq-btn-secondary shrink-0" [disabled]="!selectedPoId" (click)="runPoMatch()">
                  Run PO Match
                </button>
              </div>
            } @else {
              <p class="m-0 text-xs text-on-surface-variant">Read-only view for your role.</p>
            }
            @if (matchResult(); as m) {
              <div class="mt-3 flex flex-wrap items-center gap-3">
                <app-status-badge [status]="m.matchStatus" />
                <span>Matched: <app-money-display [amount]="m.matchedAmount" [currencyCode]="inv.currencyCode" /></span>
                <span>Unmatched: <app-money-display [amount]="m.unmatchedAmount" [currencyCode]="inv.currencyCode" /></span>
              </div>
            }
          </section>
        </div>

        <section class="iq-card">
          <div class="flex items-center justify-between gap-3 flex-wrap mb-3">
            <h2 class="m-0 font-display text-base font-semibold">AI Extraction &amp; Pipeline Progress</h2>
            @if (extraction(); as ext) {
              <div class="flex items-center gap-2 text-xs">
                <span class="font-mono px-2 py-0.5 rounded bg-surface-container text-on-surface">
                  {{ ext.modelProvider || 'UNKNOWN' }} · {{ ext.modelName || '—' }}
                </span>
                @if (ext.validationStatus) {
                  <app-status-badge [status]="ext.validationStatus" />
                }
              </div>
            }
          </div>

          @if (inv.status === 'UPLOADED' || inv.status === 'QUEUED' || inv.status === 'PROCESSING') {
            <p class="m-0 text-xs text-on-surface-variant">
              Status is <strong class="font-mono">{{ inv.status }}</strong> — background worker is processing this document. Click <strong>Refresh</strong> in a few seconds.
            </p>
          } @else if (extraction(); as ext) {
            <div class="flex flex-col gap-2">
              <div class="flex flex-wrap gap-4 text-xs text-on-surface-variant">
                <span>Execution: <strong class="font-mono text-on-surface">{{ ext.executionStatus || '—' }}</strong></span>
                <span>Tokens (In / Out): <strong class="font-mono text-on-surface">{{ ext.inputTokens ?? '—' }} / {{ ext.outputTokens ?? '—' }}</strong></span>
                @if (ext.errorCategory) {
                  <span class="text-error">Error: {{ ext.errorCategory }}</span>
                }
              </div>
              <pre class="m-0 p-3 rounded-lg bg-surface-low border border-outline-variant/50 font-mono text-[11px] overflow-x-auto">{{ ext.resultJson | json }}</pre>
            </div>
          } @else {
            <p class="m-0 text-xs text-on-surface-variant">No AI extraction record found for this invoice yet.</p>
          }
        </section>

        @if (canReviewOrOperate() && inv.status === 'NEEDS_REVIEW') {
          <section class="iq-card">
            <h2 class="m-0 mb-3 font-display text-base font-semibold">Field Correction (Human Review)</h2>
            <form [formGroup]="correctionForm" (ngSubmit)="submitCorrection()" class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3">
              <div>
                <label class="iq-label" for="corr-num">Invoice Number <span class="text-danger-text" aria-hidden="true">*</span></label>
                <input id="corr-num" type="text" class="iq-input font-mono" formControlName="invoiceNumber" maxlength="128" />
                <app-field-error [control]="correctionForm.controls.invoiceNumber" label="Invoice number" />
              </div>
              <div>
                <label class="iq-label" for="corr-date">Invoice Date</label>
                <input id="corr-date" type="date" class="iq-input" formControlName="invoiceDate" />
              </div>
              <div>
                <label class="iq-label" for="corr-due">Due Date</label>
                <input id="corr-due" type="date" class="iq-input" formControlName="dueDate" />
              </div>
              <div>
                <label class="iq-label" for="corr-total">Total Amount</label>
                <input id="corr-total" type="number" step="0.01" min="0" class="iq-input font-mono" formControlName="totalAmount" />
                <app-field-error [control]="correctionForm.controls.totalAmount" label="Total amount" />
              </div>
              <div class="col-span-full">
                <label class="iq-label" for="corr-reason">Correction Reason</label>
                <input id="corr-reason" type="text" class="iq-input" formControlName="reason" maxlength="512" placeholder="Verified against source PDF" />
                <app-field-error [control]="correctionForm.controls.reason" label="Correction reason" />
              </div>
              <div class="col-span-full">
                <button type="submit" class="iq-btn iq-btn-primary">Save Correction &amp; Re-validate</button>
              </div>
            </form>
          </section>
        }
      }
    </div>
  `,
})
export class InvoiceDetailComponent implements OnInit, OnDestroy {
  private readonly route = inject(ActivatedRoute);
  private readonly http = inject(HttpClient);
  private readonly fb = inject(NonNullableFormBuilder);
  private readonly auth = inject(AuthService);

  readonly canOperate = computed(() => this.auth.hasAnyRole('ADMIN', 'USER'));
  readonly canReviewOrOperate = computed(() =>
    this.auth.hasAnyRole('ADMIN', 'MANAGER', 'USER')
  );

  readonly invoice = signal<InvoiceDetail | null>(null);
  readonly extraction = signal<InvoiceExtractionSummary | null>(null);
  readonly purchaseOrders = signal<PurchaseOrder[]>([]);
  readonly matchResult = signal<MatchResult | null>(null);
  readonly errorMessage = signal<string | null>(null);
  readonly feedbackMessage = signal<string | null>(null);

  selectedPoId = '';
  private invoiceId = '';
  private pollTimer: ReturnType<typeof setInterval> | null = null;

  readonly correctionForm = this.fb.group({
    invoiceNumber: ['', [Validators.required, Validators.maxLength(128)]],
    invoiceDate: [''],
    dueDate: [''],
    totalAmount: [0, [Validators.min(0)]],
    reason: ['', [Validators.maxLength(512)]],
  });

  ngOnInit(): void {
    this.invoiceId = this.route.snapshot.paramMap.get('id') ?? '';
    this.loadInvoice();
    this.http.get<PageResponse<PurchaseOrder>>('/api/v1/purchase-orders', { params: { size: '100' } }).subscribe({
      next: (page) => this.purchaseOrders.set(page.content),
    });
  }

  ngOnDestroy(): void {
    this.stopPolling();
  }

  private syncPolling(status: string): void {
    const inFlight = status === 'UPLOADED' || status === 'QUEUED' || status === 'PROCESSING';
    if (inFlight && !this.pollTimer) {
      this.pollTimer = setInterval(() => this.loadInvoice(), 3000);
    } else if (!inFlight && this.pollTimer) {
      this.stopPolling();
    }
  }

  private stopPolling(): void {
    if (this.pollTimer) {
      clearInterval(this.pollTimer);
      this.pollTimer = null;
    }
  }

  loadInvoice(): void {
    this.http.get<InvoiceDetail>(`/api/v1/invoices/${this.invoiceId}`).subscribe({
      next: (inv) => {
        this.invoice.set(inv);
        this.syncPolling(inv.status);
        this.correctionForm.patchValue({
          invoiceNumber: inv.invoiceNumber ?? '',
          invoiceDate: inv.invoiceDate ?? '',
          dueDate: inv.dueDate ?? '',
          totalAmount: inv.totalAmount ?? 0,
        });
      },
      error: (err) => this.errorMessage.set(extractApiErrorMessage(err, 'Failed to load invoice')),
    });
    this.http.get<InvoiceExtractionSummary>(`/api/v1/invoices/${this.invoiceId}/extraction`).subscribe({
      next: (ext) => this.extraction.set(ext ?? null),
      error: () => this.extraction.set(null),
    });
  }

  runPoMatch(): void {
    if (!this.selectedPoId) {
      return;
    }
    this.errorMessage.set(null);
    this.http
      .post<MatchResult>(`/api/v1/invoices/${this.invoiceId}/match/${this.selectedPoId}`, null)
      .subscribe({
        next: (res) => this.matchResult.set(res),
        error: (err) => this.errorMessage.set(extractApiErrorMessage(err, 'PO match failed')),
      });
  }

  submitCorrection(): void {
    this.errorMessage.set(null);
    const val = this.correctionForm.getRawValue();
    this.http
      .post(`/api/v1/invoices/${this.invoiceId}/corrections`, {
        invoiceNumber: val.invoiceNumber,
        invoiceDate: val.invoiceDate || null,
        dueDate: val.dueDate || null,
        totalAmount: val.totalAmount,
        reason: val.reason,
      })
      .subscribe({
        next: () => {
          this.feedbackMessage.set('Correction saved and invoice routed to READY_FOR_APPROVAL.');
          this.loadInvoice();
        },
        error: (err) => this.errorMessage.set(extractApiErrorMessage(err, 'Failed to apply correction')),
      });
  }

  submitForApproval(): void {
    this.errorMessage.set(null);
    this.http.post(`/api/v1/invoices/${this.invoiceId}/submit-for-approval`, null).subscribe({
      next: () => {
        this.feedbackMessage.set('Invoice submitted for approval.');
        this.loadInvoice();
      },
      error: (err) => this.errorMessage.set(extractApiErrorMessage(err, 'Submit for approval failed')),
    });
  }

  cancelInvoice(): void {
    this.errorMessage.set(null);
    this.http.post(`/api/v1/invoices/${this.invoiceId}/cancel`, null).subscribe({
      next: () => {
        this.feedbackMessage.set('Invoice cancelled.');
        this.loadInvoice();
      },
      error: (err) => this.errorMessage.set(extractApiErrorMessage(err, 'Cancel failed')),
    });
  }
}
