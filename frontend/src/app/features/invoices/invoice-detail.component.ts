import { JsonPipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import {
  ChangeDetectionStrategy,
  Component,
  OnDestroy,
  OnInit,
  computed,
  inject,
  signal,
} from '@angular/core';
import {
  FormsModule,
  NonNullableFormBuilder,
  ReactiveFormsModule,
  Validators,
} from '@angular/forms';
import { DomSanitizer, SafeResourceUrl } from '@angular/platform-browser';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { extractApiErrorMessage } from '../../core/api/api-error.util';
import {
  InvoiceDetail,
  InvoiceExtractionSummary,
  MatchResult,
  PageResponse,
  PendingApprovalTask,
  PurchaseOrder,
} from '../../core/api/api.models';
import { AuthService } from '../../core/auth/auth.service';
import { FieldErrorComponent } from '../../shared/components/field-error/field-error.component';
import { MoneyDisplayComponent } from '../../shared/components/money-display/money-display.component';
import { StatusBadgeComponent } from '../../shared/components/status-badge/status-badge.component';

@Component({
  selector: 'app-invoice-detail',
  standalone: true,
  imports: [
    RouterLink,
    FormsModule,
    ReactiveFormsModule,
    JsonPipe,
    StatusBadgeComponent,
    MoneyDisplayComponent,
    FieldErrorComponent,
  ],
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
        @if (inv.status === 'FAILED') {
          <div class="iq-alert-error flex items-start gap-2.5" role="alert">
            <span class="material-symbols-outlined text-[20px] shrink-0" aria-hidden="true"
              >error</span
            >
            <div>
              <div class="font-semibold">Invalid Invoice</div>
              <div class="text-xs mt-0.5">
                AI analysis or structural validation rejected this document as invalid or not an
                invoice.
              </div>
            </div>
          </div>
        }
        <header class="iq-card flex flex-wrap justify-between items-center gap-4">
          <div>
            <div class="flex items-center gap-3">
              <h1 class="m-0 font-display text-[22px] font-semibold">
                {{ inv.invoiceNumber || 'Unnumbered Invoice' }}
              </h1>
              <app-status-badge [status]="inv.status" />
            </div>
            <p class="m-0 mt-1 font-mono text-xs text-on-surface-variant">
              Document: {{ inv.originalFilename }} · {{ (inv.sizeBytes / 1024).toFixed(1) }} KB ·
              v{{ inv.version }}
            </p>
          </div>
          <div class="flex gap-2">
            @if (canReviewOrOperate() && inv.status === 'READY_FOR_APPROVAL') {
              <button type="button" class="iq-btn iq-btn-primary" (click)="submitForApproval()">
                Submit for Approval
              </button>
            }
            @if (
              canOperate() &&
              inv.status !== 'APPROVED' &&
              inv.status !== 'REJECTED' &&
              inv.status !== 'CANCELLED'
            ) {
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
                <dd class="m-0 font-medium">
                  <app-money-display [amount]="inv.totalAmount" [currencyCode]="inv.currencyCode" />
                </dd>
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
                    <option [value]="po.id">
                      {{ po.poNumber }} ({{ po.currencyCode }} {{ po.totalAmount }})
                    </option>
                  }
                </select>
                <button
                  type="button"
                  class="iq-btn iq-btn-secondary shrink-0"
                  [disabled]="!selectedPoId"
                  (click)="runPoMatch()">
                  Run PO Match
                </button>
              </div>
            } @else {
              <p class="m-0 text-xs text-on-surface-variant">Read-only view for your role.</p>
            }
            @if (matchResult(); as m) {
              <div class="mt-3 flex flex-wrap items-center gap-3">
                <app-status-badge [status]="m.matchStatus" />
                <span
                  >Matched:
                  <app-money-display [amount]="m.matchedAmount" [currencyCode]="inv.currencyCode"
                /></span>
                <span
                  >Unmatched:
                  <app-money-display [amount]="m.unmatchedAmount" [currencyCode]="inv.currencyCode"
                /></span>
              </div>
            }
          </section>
        </div>

        <div class="grid grid-cols-1 lg:grid-cols-2 gap-4 items-start">
          <section class="iq-card">
            <div class="flex items-center justify-between gap-2 flex-wrap mb-3">
              <h2 class="m-0 font-display text-base font-semibold">Source Invoice Document</h2>
              @if (documentImageUrl()) {
                <div class="flex items-center gap-2">
                  <button
                    type="button"
                    class="iq-btn iq-btn-secondary py-1 px-2.5 text-xs"
                    (click)="openDocument()">
                    Open
                  </button>
                  <button
                    type="button"
                    class="iq-btn iq-btn-secondary py-1 px-2.5 text-xs"
                    (click)="downloadDocument()">
                    Download
                  </button>
                </div>
              }
            </div>
            @if (documentLoading()) {
              <p class="m-0 text-xs text-on-surface-variant">Loading document preview...</p>
            } @else if (documentError()) {
              <div class="iq-alert-error">{{ documentError() }}</div>
            } @else if (isPdf() && documentPreviewUrl(); as pdfUrl) {
              <iframe
                [src]="pdfUrl"
                [title]="inv.originalFilename"
                class="w-full h-[640px] rounded-lg border border-outline-variant/50 bg-surface-low"></iframe>
            } @else if (isImage() && documentImageUrl(); as imgUrl) {
              <img
                [src]="imgUrl"
                [alt]="inv.originalFilename"
                class="w-full max-h-[640px] object-contain rounded-lg border border-outline-variant/50 bg-surface-low" />
            } @else if (documentImageUrl()) {
              <p class="m-0 text-xs text-on-surface-variant">
                Inline preview is not supported for
                <span class="font-mono">{{ inv.contentType }}</span>. Use Open or Download above.
              </p>
            }
          </section>

          <section class="iq-card">
            <div class="flex items-center justify-between gap-3 flex-wrap mb-3">
              <h2 class="m-0 font-display text-base font-semibold">
                AI Extraction &amp; Pipeline Progress
              </h2>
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

            @if (
              inv.status === 'UPLOADED' || inv.status === 'QUEUED' || inv.status === 'PROCESSING'
            ) {
              <p class="m-0 text-xs text-on-surface-variant">
                Status is <strong class="font-mono">{{ inv.status }}</strong> — background worker is
                processing this document. Click <strong>Refresh</strong> in a few seconds.
              </p>
            } @else if (extraction(); as ext) {
              <div class="flex flex-col gap-2">
                @if (ext.errorCategory || ext.executionStatus === 'FAILED') {
                  <div class="iq-alert-error text-xs" role="alert">
                    <strong>AI Extraction Issue ({{ ext.errorCategory || 'FAILED' }}):</strong>
                    {{ formatAiError(ext.errorCategory) }}
                  </div>
                }
                <div class="flex flex-wrap gap-4 text-xs text-on-surface-variant">
                  <span
                    >Execution:
                    <strong class="font-mono text-on-surface">{{
                      ext.executionStatus || '—'
                    }}</strong></span
                  >
                  <span
                    >Tokens (In / Out):
                    <strong class="font-mono text-on-surface"
                      >{{ ext.inputTokens ?? '—' }} / {{ ext.outputTokens ?? '—' }}</strong
                    ></span
                  >
                </div>
                @if (extractedView(); as view) {
                  @if (view.isInvoice === false) {
                    <div class="iq-alert-error text-xs" role="alert">
                      <strong>Rejected as Non-Invoice:</strong>
                      {{ view.rejectionReason || 'Document was classified as not an invoice.' }}
                    </div>
                  }

                  <div
                    class="grid grid-cols-2 sm:grid-cols-3 gap-2.5 p-3 rounded-lg bg-surface-low border border-outline-variant/50 text-xs">
                    <div>
                      <div class="text-on-surface-variant">Vendor</div>
                      <div class="font-semibold text-on-surface truncate">
                        {{ view.vendorName || '—' }}
                      </div>
                    </div>
                    <div>
                      <div class="text-on-surface-variant">Vendor Tax ID</div>
                      <div class="font-mono text-on-surface">{{ view.vendorTaxId || '—' }}</div>
                    </div>
                    <div>
                      <div class="text-on-surface-variant">Invoice #</div>
                      <div class="font-mono font-semibold text-on-surface">
                        {{ view.invoiceNumber || '—' }}
                      </div>
                    </div>
                    <div>
                      <div class="text-on-surface-variant">Invoice Date</div>
                      <div class="font-medium text-on-surface">{{ view.invoiceDate || '—' }}</div>
                    </div>
                    <div>
                      <div class="text-on-surface-variant">Due Date</div>
                      <div class="font-medium text-on-surface">{{ view.dueDate || '—' }}</div>
                    </div>
                    <div>
                      <div class="text-on-surface-variant">Currency</div>
                      <div class="font-mono font-medium text-on-surface">
                        {{ view.currencyCode || inv.currencyCode }}
                      </div>
                    </div>
                  </div>

                  <div
                    class="grid grid-cols-2 sm:grid-cols-4 gap-2.5 p-3 rounded-lg bg-surface-low border border-outline-variant/50 text-xs">
                    <div>
                      <div class="text-on-surface-variant">Subtotal</div>
                      <div class="font-medium">
                        <app-money-display
                          [amount]="view.subtotalAmount"
                          [currencyCode]="view.currencyCode || inv.currencyCode" />
                      </div>
                    </div>
                    <div>
                      <div class="text-on-surface-variant">Discount</div>
                      <div class="font-medium">
                        <app-money-display
                          [amount]="view.discountAmount"
                          [currencyCode]="view.currencyCode || inv.currencyCode" />
                      </div>
                    </div>
                    <div>
                      <div class="text-on-surface-variant">Tax</div>
                      <div class="font-medium">
                        <app-money-display
                          [amount]="view.taxAmount"
                          [currencyCode]="view.currencyCode || inv.currencyCode" />
                      </div>
                    </div>
                    <div>
                      <div class="text-on-surface-variant">Total</div>
                      <div class="font-semibold">
                        <app-money-display
                          [amount]="view.totalAmount"
                          [currencyCode]="view.currencyCode || inv.currencyCode" />
                      </div>
                    </div>
                  </div>

                  @if (view.uncertainFields.length > 0) {
                    <div
                      class="p-3 rounded-lg bg-warning-container text-on-warning-container text-xs">
                      <div class="font-semibold mb-1.5">Uncertain / Missing Fields</div>
                      <div class="flex flex-wrap gap-1.5">
                        @for (field of view.uncertainFields; track field) {
                          <span class="px-2 py-0.5 rounded bg-surface-lowest/75 font-mono">{{
                            field
                          }}</span>
                        }
                      </div>
                    </div>
                  }

                  @if (view.lineItems.length > 0) {
                    <div class="iq-table-wrap">
                      <table class="iq-table">
                        <thead>
                          <tr>
                            <th>#</th>
                            <th>Description</th>
                            <th>Qty</th>
                            <th>Unit Price</th>
                            <th>Total</th>
                          </tr>
                        </thead>
                        <tbody>
                          @for (li of view.lineItems; track li.lineNumber) {
                            <tr>
                              <td class="font-mono text-xs">{{ li.lineNumber }}</td>
                              <td class="text-xs">{{ li.description }}</td>
                              <td class="font-mono text-xs">{{ li.quantity ?? '—' }}</td>
                              <td class="text-xs">
                                <app-money-display
                                  [amount]="li.unitPrice"
                                  [currencyCode]="view.currencyCode || inv.currencyCode" />
                              </td>
                              <td class="text-xs font-medium">
                                <app-money-display
                                  [amount]="li.lineTotal"
                                  [currencyCode]="view.currencyCode || inv.currencyCode" />
                              </td>
                            </tr>
                          }
                        </tbody>
                      </table>
                    </div>
                  }

                  @if (view.taxes.length > 0) {
                    <div class="iq-table-wrap">
                      <table class="iq-table">
                        <thead>
                          <tr>
                            <th>Tax</th>
                            <th>Rate</th>
                            <th>Taxable</th>
                            <th>Amount</th>
                          </tr>
                        </thead>
                        <tbody>
                          @for (t of view.taxes; track $index) {
                            <tr>
                              <td class="font-mono text-xs">
                                {{ t.taxSchemeCode || '' }} {{ t.taxTypeCode || 'TAX' }}
                              </td>
                              <td class="font-mono text-xs">
                                {{ t.taxRate !== null ? (t.taxRate * 100).toFixed(2) + '%' : '—' }}
                              </td>
                              <td class="text-xs">
                                <app-money-display
                                  [amount]="t.taxableAmount"
                                  [currencyCode]="view.currencyCode || inv.currencyCode" />
                              </td>
                              <td class="text-xs font-medium">
                                <app-money-display
                                  [amount]="t.taxAmount"
                                  [currencyCode]="view.currencyCode || inv.currencyCode" />
                              </td>
                            </tr>
                          }
                        </tbody>
                      </table>
                    </div>
                  }
                }

                <details class="mt-1">
                  <summary class="text-xs text-on-surface-variant cursor-pointer select-none">
                    View Raw Extraction JSON
                  </summary>
                  <pre
                    class="m-0 mt-2 p-3 rounded-lg bg-surface-low border border-outline-variant/50 font-mono text-xs overflow-x-auto max-h-[360px]"
                    >{{ ext.resultJson | json }}</pre>
                </details>
              </div>
            } @else {
              <p class="m-0 text-xs text-on-surface-variant">
                No AI extraction record found for this invoice yet.
              </p>
            }
          </section>
        </div>

        @if (canApprove() && inv.status === 'PENDING_APPROVAL') {
          <section class="iq-card">
            <div class="flex items-center justify-between gap-2 flex-wrap mb-3">
              <div>
                <h2 class="m-0 font-display text-base font-semibold">Approval Decision</h2>
                <p class="m-0 mt-0.5 text-xs text-on-surface-variant">
                  Approve or reject this invoice directly. Separation of duties is enforced
                  server-side.
                </p>
              </div>
              @if (pendingApprovalTask(); as task) {
                <span class="font-mono text-xs text-on-surface-variant">
                  Task {{ task.taskId.slice(0, 8) }} · Step {{ task.stepNumber }}
                </span>
              }
            </div>
            @if (pendingApprovalTask(); as task) {
              @if (isOwnInvoice()) {
                <div
                  class="mb-3 px-3 py-2 rounded-lg bg-warning-container text-on-warning-container text-xs">
                  @if (isAdmin()) {
                    You uploaded this invoice. Standard approval is blocked by separation of duties;
                    as
                    <strong>ADMIN</strong> you can Force Approve with a mandatory override reason.
                  } @else {
                    You uploaded this invoice. Another ADMIN or MANAGER must approve it.
                  }
                </div>
              }
              @if (isOwnInvoice()) {
                <div
                  class="mb-3 px-3 py-2 rounded-lg bg-warning-container text-on-warning-container text-xs">
                  @if (isAdmin()) {
                    You uploaded this invoice. Standard approval is blocked by separation of duties;
                    as
                    <strong>ADMIN</strong> you can Force Approve with a mandatory override reason.
                  } @else {
                    You uploaded this invoice. Another ADMIN or MANAGER must approve it.
                  }
                </div>
              }
              <div class="flex flex-wrap gap-2">
                <input
                  type="text"
                  class="iq-input flex-1 min-w-[220px]"
                  [placeholder]="
                    isOwnInvoice() && isAdmin()
                      ? 'Override / decision reason (required)'
                      : 'Decision reason (required for rejection)'
                  "
                  [(ngModel)]="decisionReason" />
                @if (!isOwnInvoice()) {
                  <button
                    type="button"
                    class="iq-btn iq-btn-primary"
                    [disabled]="deciding()"
                    (click)="decideApproval(task.taskId, 'APPROVED')">
                    Approve
                  </button>
                } @else if (isAdmin()) {
                  <button
                    type="button"
                    class="iq-btn iq-btn-primary"
                    [disabled]="deciding()"
                    (click)="decideApproval(task.taskId, 'APPROVED', true)">
                    Force Approve (Admin Override)
                  </button>
                }
                @if (!isOwnInvoice() || isAdmin()) {
                  <button
                    type="button"
                    class="iq-btn iq-btn-danger"
                    [disabled]="deciding()"
                    (click)="decideApproval(task.taskId, 'REJECTED', isOwnInvoice())">
                    Reject
                  </button>
                }
              </div>
            } @else {
              <p class="m-0 text-xs text-on-surface-variant">
                No pending approval task found for your role on this invoice.
              </p>
            }
          </section>
        }

        @if (canReviewOrOperate() && inv.status === 'NEEDS_REVIEW') {
          <section class="iq-card">
            <h2 class="m-0 mb-3 font-display text-base font-semibold">
              Field Correction (Human Review)
            </h2>
            <form
              [formGroup]="correctionForm"
              (ngSubmit)="submitCorrection()"
              class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3">
              <div>
                <label class="iq-label" for="corr-num"
                  >Invoice Number <span class="text-error" aria-hidden="true">*</span></label
                >
                <input
                  id="corr-num"
                  type="text"
                  class="iq-input font-mono"
                  formControlName="invoiceNumber"
                  maxlength="128" />
                <app-field-error
                  [control]="correctionForm.controls.invoiceNumber"
                  label="Invoice number" />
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
                <input
                  id="corr-total"
                  type="number"
                  step="0.01"
                  min="0"
                  class="iq-input font-mono"
                  formControlName="totalAmount" />
                <app-field-error
                  [control]="correctionForm.controls.totalAmount"
                  label="Total amount" />
              </div>
              <div class="col-span-full">
                <label class="iq-label" for="corr-reason">Correction Reason</label>
                <input
                  id="corr-reason"
                  type="text"
                  class="iq-input"
                  formControlName="reason"
                  maxlength="512"
                  placeholder="Verified against source PDF" />
                <app-field-error
                  [control]="correctionForm.controls.reason"
                  label="Correction reason" />
              </div>
              <div class="col-span-full">
                <button type="submit" class="iq-btn iq-btn-primary">
                  Save Correction &amp; Re-validate
                </button>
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
  private readonly sanitizer = inject(DomSanitizer);

  readonly canOperate = computed(() => this.auth.hasAnyRole('ADMIN', 'USER'));
  readonly canReviewOrOperate = computed(() => this.auth.hasAnyRole('ADMIN', 'MANAGER', 'USER'));
  readonly canApprove = computed(() => this.auth.hasAnyRole('ADMIN', 'MANAGER'));
  readonly isAdmin = computed(() => this.auth.hasAnyRole('ADMIN'));
  readonly isOwnInvoice = computed(() => {
    const inv = this.invoice();
    const uid = this.auth.session()?.userId;
    return Boolean(inv && uid && inv.uploadedBy === uid);
  });

  readonly invoice = signal<InvoiceDetail | null>(null);
  readonly extraction = signal<InvoiceExtractionSummary | null>(null);
  readonly purchaseOrders = signal<PurchaseOrder[]>([]);
  readonly matchResult = signal<MatchResult | null>(null);
  readonly pendingApprovalTask = signal<PendingApprovalTask | null>(null);
  readonly deciding = signal(false);
  readonly errorMessage = signal<string | null>(null);
  readonly feedbackMessage = signal<string | null>(null);
  readonly documentPreviewUrl = signal<SafeResourceUrl | null>(null);
  readonly documentImageUrl = signal<string | null>(null);
  readonly documentLoading = signal(false);
  readonly documentError = signal<string | null>(null);

  readonly isPdf = computed(() =>
    (this.invoice()?.contentType ?? '').toLowerCase().includes('pdf'),
  );
  readonly isImage = computed(() =>
    (this.invoice()?.contentType ?? '').toLowerCase().startsWith('image/'),
  );

  readonly extractedView = computed(() => {
    const raw = this.extraction()?.resultJson;
    if (!raw || typeof raw !== 'object') {
      return null;
    }
    const asStr = (v: unknown): string | null =>
      typeof v === 'string' && v.trim() ? v.trim() : null;
    const asNum = (v: unknown): number | null =>
      typeof v === 'number' && !Number.isNaN(v) ? v : null;
    const rawLines = Array.isArray(raw['lineItems']) ? raw['lineItems'] : [];
    const rawTaxes = Array.isArray(raw['taxes']) ? raw['taxes'] : [];
    const rawUncertain = Array.isArray(raw['uncertainFields']) ? raw['uncertainFields'] : [];

    return {
      isInvoice: typeof raw['isInvoice'] === 'boolean' ? raw['isInvoice'] : null,
      rejectionReason: asStr(raw['rejectionReason']),
      vendorName: asStr(raw['vendorName']),
      vendorTaxId: asStr(raw['vendorTaxId']),
      invoiceNumber: asStr(raw['invoiceNumber']),
      invoiceDate: asStr(raw['invoiceDate']),
      dueDate: asStr(raw['dueDate']),
      currencyCode: asStr(raw['currencyCode']),
      subtotalAmount: asNum(raw['subtotalAmount']),
      discountAmount: asNum(raw['discountAmount']),
      taxAmount: asNum(raw['taxAmount']),
      totalAmount: asNum(raw['totalAmount']),
      uncertainFields: rawUncertain.filter(
        (f): f is string => typeof f === 'string' && f.length > 0,
      ),
      lineItems: rawLines.map((item: Record<string, unknown>, idx: number) => ({
        lineNumber: asNum(item['lineNumber']) ?? idx + 1,
        description: asStr(item['description']) ?? '—',
        quantity: asNum(item['quantity']),
        unitPrice: asNum(item['unitPrice']),
        lineTotal: asNum(item['lineTotal']),
      })),
      taxes: rawTaxes.map((t: Record<string, unknown>) => ({
        taxSchemeCode: asStr(t['taxSchemeCode']),
        taxTypeCode: asStr(t['taxTypeCode']),
        taxRate: asNum(t['taxRate']),
        taxableAmount: asNum(t['taxableAmount']),
        taxAmount: asNum(t['taxAmount']),
      })),
    };
  });

  selectedPoId = '';
  decisionReason = '';
  private invoiceId = '';
  private pollTimer: ReturnType<typeof setInterval> | null = null;
  private rawDocumentObjectUrl: string | null = null;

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
    this.loadDocument();
    this.http
      .get<PageResponse<PurchaseOrder>>('/api/v1/purchase-orders', { params: { size: '100' } })
      .subscribe({
        next: (page) => this.purchaseOrders.set(page.content),
      });
  }

  ngOnDestroy(): void {
    this.stopPolling();
    this.revokeDocumentUrl();
  }

  private revokeDocumentUrl(): void {
    if (this.rawDocumentObjectUrl) {
      URL.revokeObjectURL(this.rawDocumentObjectUrl);
      this.rawDocumentObjectUrl = null;
    }
    this.documentPreviewUrl.set(null);
    this.documentImageUrl.set(null);
  }

  loadDocument(): void {
    if (!this.invoiceId || this.rawDocumentObjectUrl || this.documentLoading()) {
      return;
    }
    this.documentLoading.set(true);
    this.documentError.set(null);
    this.http
      .get(`/api/v1/invoices/${this.invoiceId}/document`, { responseType: 'blob' })
      .subscribe({
        next: (blob) => {
          this.revokeDocumentUrl();
          const url = URL.createObjectURL(blob);
          this.rawDocumentObjectUrl = url;
          this.documentImageUrl.set(url);
          this.documentPreviewUrl.set(this.sanitizer.bypassSecurityTrustResourceUrl(url));
          this.documentLoading.set(false);
        },
        error: (err) => {
          this.documentLoading.set(false);
          this.documentError.set(extractApiErrorMessage(err, 'Failed to load invoice document'));
        },
      });
  }

  formatAiError(errorCategory: string | null): string {
    if (errorCategory === 'GEMINI_API_KEY_MISSING') {
      return 'GEMINI_API_KEY is not configured on the backend. Enter or verify the invoice fields manually.';
    }
    if (errorCategory?.startsWith('GEMINI_API_HTTP_')) {
      return `Gemini API returned ${errorCategory.replace('GEMINI_API_HTTP_', 'HTTP ')}. Routed for manual review.`;
    }
    if (errorCategory === 'GEMINI_EMPTY_RESPONSE') {
      return 'Gemini returned an empty or unreadable response. Routed for manual review.';
    }
    return 'The AI provider request failed or timed out. Routed for manual review.';
  }

  openDocument(): void {
    if (this.rawDocumentObjectUrl) {
      window.open(this.rawDocumentObjectUrl, '_blank', 'noopener,noreferrer');
    }
  }

  downloadDocument(): void {
    if (!this.rawDocumentObjectUrl) {
      return;
    }
    const a = document.createElement('a');
    a.href = this.rawDocumentObjectUrl;
    a.download = this.invoice()?.originalFilename || 'invoice-document';
    a.click();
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
        if (inv.status === 'PENDING_APPROVAL' && this.canApprove()) {
          this.loadPendingApprovalTask(inv.id);
        } else {
          this.pendingApprovalTask.set(null);
        }
      },
      error: (err) => this.errorMessage.set(extractApiErrorMessage(err, 'Failed to load invoice')),
    });
    this.http
      .get<InvoiceExtractionSummary>(`/api/v1/invoices/${this.invoiceId}/extraction`)
      .subscribe({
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
        error: (err) =>
          this.errorMessage.set(extractApiErrorMessage(err, 'Failed to apply correction')),
      });
  }

  private loadPendingApprovalTask(invoiceId: string): void {
    this.http.get<PendingApprovalTask[]>('/api/v1/approvals/pending').subscribe({
      next: (tasks) => {
        this.pendingApprovalTask.set(tasks.find((t) => t.invoiceId === invoiceId) ?? null);
      },
      error: () => this.pendingApprovalTask.set(null),
    });
  }

  decideApproval(taskId: string, decision: 'APPROVED' | 'REJECTED', forceOverride = false): void {
    this.errorMessage.set(null);
    this.feedbackMessage.set(null);
    const reason = this.decisionReason.trim();
    if ((decision === 'REJECTED' || forceOverride) && !reason) {
      this.errorMessage.set(
        forceOverride
          ? 'Override reason is required for ADMIN self-approval.'
          : 'Rejection reason is required.',
      );
      return;
    }
    this.deciding.set(true);
    this.http
      .post(`/api/v1/approvals/tasks/${taskId}/decide`, {
        decision,
        reason: reason || null,
        forceOverride,
      })
      .subscribe({
        next: () => {
          this.deciding.set(false);
          this.decisionReason = '';
          this.feedbackMessage.set(
            forceOverride
              ? `Invoice ${decision.toLowerCase()} via ADMIN override (audited).`
              : `Invoice ${decision.toLowerCase()}.`,
          );
          this.loadInvoice();
        },
        error: (err) => {
          this.deciding.set(false);
          this.errorMessage.set(extractApiErrorMessage(err, 'Failed to record approval decision'));
        },
      });
  }

  submitForApproval(): void {
    this.errorMessage.set(null);
    this.http.post(`/api/v1/invoices/${this.invoiceId}/submit-for-approval`, null).subscribe({
      next: () => {
        this.feedbackMessage.set('Invoice submitted for approval.');
        this.loadInvoice();
      },
      error: (err) =>
        this.errorMessage.set(extractApiErrorMessage(err, 'Submit for approval failed')),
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
