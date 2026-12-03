import { HttpClient } from '@angular/common/http';
import {
  ChangeDetectionStrategy,
  Component,
  OnDestroy,
  OnInit,
  inject,
  output,
  signal,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { extractApiErrorMessage } from '../../../core/api/api-error.util';
import {
  InvoiceDetail,
  InvoiceExtractionSummary,
  InvoiceUploadResult,
  PageResponse,
  Vendor,
} from '../../../core/api/api.models';

const MAX_FILE_BYTES = 20 * 1024 * 1024;
const ALLOWED_MIME_TYPES = new Set([
  'application/pdf',
  'application/x-pdf',
  'image/jpeg',
  'image/png',
  'image/webp',
  'image/gif',
  'image/bmp',
  'image/x-ms-bmp',
  'image/tiff',
  'image/heic',
  'image/heif',
]);
const ALLOWED_EXTENSIONS = /\.(pdf|jpe?g|png|webp|gif|bmp|tiff?|heic|heif)$/i;

@Component({
  selector: 'app-upload-invoice-modal',
  standalone: true,
  imports: [FormsModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div
      class="fixed inset-0 z-50 bg-black/45 flex items-center justify-center p-4"
      (click)="closed.emit()">
      <div
        class="w-full max-w-md bg-surface-lowest border border-outline-variant rounded-xl shadow-xl overflow-hidden"
        role="dialog"
        aria-modal="true"
        aria-labelledby="upload-title"
        (click)="$event.stopPropagation()">
        <header
          class="flex items-start justify-between px-5 py-4 border-b border-outline-variant/50">
          <div>
            <h2 id="upload-title" class="m-0 font-display text-lg font-semibold">Upload Invoice</h2>
            <p class="m-0 mt-0.5 text-xs text-on-surface-variant">
              Supported: PDF, PNG, JPEG, WEBP, GIF, BMP, TIFF, HEIC (max 20 MB)
            </p>
          </div>
          <button
            type="button"
            class="p-1 rounded-lg text-on-surface-variant hover:text-on-surface hover:bg-surface-low cursor-pointer"
            aria-label="Close"
            (click)="closed.emit()">
            <span class="material-symbols-outlined">close</span>
          </button>
        </header>

        <div class="p-5 flex flex-col gap-4">
          @if (errorMessage()) {
            <div class="iq-alert-error" role="alert">{{ errorMessage() }}</div>
          }

          @if (analysisStage(); as stage) {
            <div class="flex flex-col gap-3">
              @if (stage === 'ANALYZING') {
                <div
                  class="px-4 py-3 rounded-lg bg-info-container text-on-info-container text-sm flex items-center gap-2.5">
                  <span
                    class="material-symbols-outlined animate-spin text-[20px]"
                    aria-hidden="true"
                    >progress_activity</span
                  >
                  <div>
                    <div class="font-semibold">Stage 1/3 — Checking invoice validity</div>
                    <div class="text-xs opacity-90">
                      AI is verifying whether this is a valid invoice and extracting fields...
                    </div>
                  </div>
                </div>
              } @else if (stage === 'INVALID') {
                <div class="iq-alert-error flex items-start gap-2.5" role="alert">
                  <span class="material-symbols-outlined text-[20px] shrink-0" aria-hidden="true"
                    >error</span
                  >
                  <div>
                    <div class="font-semibold">Invalid Invoice Detected</div>
                    <div class="text-xs mt-0.5">{{ analysisMessage() }}</div>
                  </div>
                </div>
              } @else if (stage === 'NEEDS_REVIEW') {
                <div
                  class="px-4 py-3 rounded-lg bg-warning-container text-on-warning-container text-sm flex items-start gap-2.5"
                  role="alert">
                  <span class="material-symbols-outlined text-[20px] shrink-0" aria-hidden="true"
                    >warning</span
                  >
                  <div>
                    <div class="font-semibold">Valid Invoice — Pending Human Review</div>
                    <div class="text-xs mt-0.5">{{ analysisMessage() }}</div>
                  </div>
                </div>
              } @else if (stage === 'VALID') {
                <div
                  class="px-4 py-3 rounded-lg bg-success-container text-on-success-container text-sm flex items-start gap-2.5"
                  role="status">
                  <span class="material-symbols-outlined text-[20px] shrink-0" aria-hidden="true"
                    >check_circle</span
                  >
                  <div>
                    <div class="font-semibold">Valid Invoice Read Successfully</div>
                    <div class="text-xs mt-0.5">{{ analysisMessage() }}</div>
                  </div>
                </div>
              } @else if (stage === 'TIMEOUT') {
                <div class="px-4 py-3 rounded-lg bg-surface-container text-on-surface text-sm">
                  <div class="font-semibold">Uploaded &amp; Queued</div>
                  <div class="text-xs mt-0.5 text-on-surface-variant">{{ analysisMessage() }}</div>
                </div>
              }
            </div>
          } @else {
            <div>
              <label class="iq-label" for="upload-vendor">Vendor (optional)</label>
              <select id="upload-vendor" class="iq-select" [(ngModel)]="selectedVendorId">
                <option value="">Auto-detect / Unassigned</option>
                @for (v of vendors(); track v.id) {
                  <option [value]="v.id">{{ v.legalName }} ({{ v.defaultCurrencyCode }})</option>
                }
              </select>
            </div>

            <div>
              <span class="iq-label">
                Invoice Document <span class="text-error" aria-hidden="true">*</span>
              </span>

              @if (selectedFile(); as file) {
                <div
                  class="p-3.5 rounded-lg border border-primary/40 bg-primary/5 flex items-center justify-between gap-3">
                  <div class="flex items-center gap-2.5 min-w-0">
                    <span
                      class="material-symbols-outlined text-primary text-[22px] shrink-0"
                      aria-hidden="true"
                      >description</span
                    >
                    <div class="min-w-0">
                      <p class="m-0 text-xs font-semibold text-on-surface truncate">
                        {{ file.name }}
                      </p>
                      <p class="m-0 font-mono text-xs text-on-surface-variant">
                        {{ formatSize(file.size) }}
                      </p>
                    </div>
                  </div>
                  <button
                    type="button"
                    class="p-1 rounded text-on-surface-variant hover:text-error cursor-pointer shrink-0"
                    aria-label="Remove selected file"
                    (click)="clearFile()">
                    <span class="material-symbols-outlined text-[18px]">close</span>
                  </button>
                </div>
              } @else {
                <label
                  for="invoice-file-input"
                  class="p-6 border-2 border-dashed rounded-xl bg-surface-low flex flex-col items-center justify-center text-center gap-1.5 cursor-pointer transition-colors"
                  [class.border-primary]="dragging()"
                  [class.bg-primary/5]="dragging()"
                  [class.border-outline-variant]="!dragging() && !fileError()"
                  [class.border-error]="!!fileError()"
                  (dragover)="onDragOver($event)"
                  (dragleave)="dragging.set(false)"
                  (drop)="onDrop($event)">
                  <span
                    class="material-symbols-outlined text-primary text-[28px]"
                    aria-hidden="true"
                    >cloud_upload</span
                  >
                  <span class="text-sm font-medium text-on-surface">
                    Click to choose a file or drag &amp; drop
                  </span>
                  <span class="text-xs text-on-surface-variant"
                    >PDF, PNG, JPEG, WEBP, GIF, BMP, TIFF, or HEIC up to 20 MB</span
                  >
                </label>
              }

              <input
                id="invoice-file-input"
                type="file"
                class="sr-only"
                accept=".pdf,.jpg,.jpeg,.png,.webp,.gif,.bmp,.tif,.tiff,.heic,.heif,application/pdf,image/jpeg,image/png,image/webp,image/gif,image/bmp,image/tiff,image/heic,image/heif"
                (change)="onFileSelected($event)" />

              @if (fileError()) {
                <p class="m-0 mt-1.5 text-xs text-error" role="alert">{{ fileError() }}</p>
              }
            </div>
          }
        </div>

        <footer
          class="px-5 py-3.5 bg-surface-low border-t border-outline-variant/50 flex justify-end gap-2">
          @if (analysisStage(); as stage) {
            <button type="button" class="iq-btn iq-btn-secondary" (click)="finishAndClose()">
              {{ stage === 'ANALYZING' ? 'Run in Background' : 'Close' }}
            </button>
            @if (uploadedResult(); as res) {
              <button
                type="button"
                class="iq-btn iq-btn-primary"
                (click)="openUploadedInvoice(res.invoiceId)">
                {{ stage === 'NEEDS_REVIEW' ? 'Open for Review' : 'View Invoice' }}
              </button>
            }
          } @else {
            <button type="button" class="iq-btn iq-btn-secondary" (click)="closed.emit()">
              Cancel
            </button>
            <button
              type="button"
              class="iq-btn iq-btn-primary"
              [disabled]="submitting()"
              (click)="submit()">
              <span class="material-symbols-outlined" aria-hidden="true">upload_file</span>
              <span>{{ submitting() ? 'Uploading...' : 'Upload & Analyze' }}</span>
            </button>
          }
        </footer>
      </div>
    </div>
  `,
})
export class UploadInvoiceModalComponent implements OnInit, OnDestroy {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);

  readonly closed = output<void>();
  readonly uploaded = output<InvoiceUploadResult>();

  readonly vendors = signal<Vendor[]>([]);
  readonly selectedFile = signal<File | null>(null);
  readonly dragging = signal(false);
  readonly submitting = signal(false);
  readonly fileError = signal<string | null>(null);
  readonly errorMessage = signal<string | null>(null);
  readonly uploadedResult = signal<InvoiceUploadResult | null>(null);
  readonly analysisStage = signal<
    'ANALYZING' | 'INVALID' | 'NEEDS_REVIEW' | 'VALID' | 'TIMEOUT' | null
  >(null);
  readonly analysisMessage = signal<string>('');
  selectedVendorId = '';
  private pollTimer: ReturnType<typeof setInterval> | null = null;
  private pollAttempts = 0;

  ngOnDestroy(): void {
    this.stopPolling();
  }

  private stopPolling(): void {
    if (this.pollTimer) {
      clearInterval(this.pollTimer);
      this.pollTimer = null;
    }
  }

  ngOnInit(): void {
    this.http.get<PageResponse<Vendor>>('/api/v1/vendors', { params: { size: 100 } }).subscribe({
      next: (page) => this.vendors.set(page.content),
      error: () => {
        /* Vendor list is optional for upload */
      },
    });
  }

  onDragOver(event: DragEvent): void {
    event.preventDefault();
    this.dragging.set(true);
  }

  onDrop(event: DragEvent): void {
    event.preventDefault();
    this.dragging.set(false);
    const file = event.dataTransfer?.files?.[0] ?? null;
    this.validateAndSetFile(file);
  }

  onFileSelected(event: Event): void {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0] ?? null;
    this.validateAndSetFile(file);
    input.value = '';
  }

  clearFile(): void {
    this.selectedFile.set(null);
    this.fileError.set(null);
    this.errorMessage.set(null);
  }

  formatSize(bytes: number): string {
    if (bytes >= 1024 * 1024) {
      return `${(bytes / (1024 * 1024)).toFixed(2)} MB`;
    }
    return `${(bytes / 1024).toFixed(1)} KB`;
  }

  private validateAndSetFile(file: File | null): void {
    this.errorMessage.set(null);
    this.fileError.set(null);
    if (!file) {
      this.selectedFile.set(null);
      return;
    }
    const validType = ALLOWED_MIME_TYPES.has(file.type) || ALLOWED_EXTENSIONS.test(file.name);
    if (!validType) {
      this.selectedFile.set(null);
      this.fileError.set('Unsupported file type. Please choose a PDF, JPEG, or PNG file.');
      return;
    }
    if (file.size === 0) {
      this.selectedFile.set(null);
      this.fileError.set('Selected file is empty.');
      return;
    }
    if (file.size > MAX_FILE_BYTES) {
      this.selectedFile.set(null);
      this.fileError.set('File exceeds the 20 MB maximum size limit.');
      return;
    }
    this.selectedFile.set(file);
  }

  submit(): void {
    if (this.submitting()) {
      return;
    }
    const file = this.selectedFile();
    if (!file) {
      this.fileError.set('Please select an invoice file (PDF, JPEG, or PNG) before uploading.');
      return;
    }
    this.submitting.set(true);
    this.errorMessage.set(null);

    const formData = new FormData();
    formData.append('file', file);
    if (this.selectedVendorId) {
      formData.append('vendorId', this.selectedVendorId);
    }

    const idempotencyKey = `ui-${crypto.randomUUID()}`;
    this.http
      .post<InvoiceUploadResult>('/api/v1/invoices/upload', formData, {
        headers: { 'Idempotency-Key': idempotencyKey },
      })
      .subscribe({
        next: (result) => {
          this.submitting.set(false);
          this.uploadedResult.set(result);
          this.analysisStage.set('ANALYZING');
          window.dispatchEvent(new CustomEvent('invoiceiq:refresh-invoices'));
          this.startAnalysisPolling(result.invoiceId);
        },
        error: (err) => {
          this.submitting.set(false);
          this.errorMessage.set(extractApiErrorMessage(err, 'Failed to upload invoice'));
        },
      });
  }

  private startAnalysisPolling(invoiceId: string): void {
    this.stopPolling();
    this.pollAttempts = 0;
    this.pollTimer = setInterval(() => {
      this.pollAttempts++;
      this.http.get<InvoiceDetail>(`/api/v1/invoices/${invoiceId}`).subscribe({
        next: (inv) => {
          if (inv.status === 'FAILED') {
            this.stopPolling();
            this.analysisStage.set('INVALID');
            this.analysisMessage.set(
              'This file was flagged as invalid or not an invoice. A notification has been added.',
            );
            this.emitRefreshEvents();
          } else if (inv.status === 'NEEDS_REVIEW') {
            this.stopPolling();
            this.analysisStage.set('NEEDS_REVIEW');
            this.analysisMessage.set(
              'Invoice was read, but some fields or validation checks are doubtful and require human review.',
            );
            this.http
              .get<InvoiceExtractionSummary>(`/api/v1/invoices/${invoiceId}/extraction`)
              .subscribe({
                next: (ext) => {
                  if (ext?.errorCategory) {
                    this.analysisMessage.set(
                      `AI extraction issue (${ext.errorCategory}). Invoice has been routed for human review.`,
                    );
                  }
                },
                error: () => {
                  /* Keep default review message */
                },
              });
            this.emitRefreshEvents();
          } else if (
            inv.status === 'READY_FOR_APPROVAL' ||
            inv.status === 'PENDING_APPROVAL' ||
            inv.status === 'APPROVED'
          ) {
            this.stopPolling();
            this.analysisStage.set('VALID');
            const label = inv.invoiceNumber ? `${inv.invoiceNumber}` : 'Invoice';
            this.analysisMessage.set(
              `${label} (${inv.currencyCode} ${inv.totalAmount ?? '—'}) passed automated checks.`,
            );
            this.emitRefreshEvents();
          } else if (this.pollAttempts >= 15) {
            this.stopPolling();
            this.analysisStage.set('TIMEOUT');
            this.analysisMessage.set(
              'AI analysis is still running in the background. You can close this dialog and check the register or notifications shortly.',
            );
            this.emitRefreshEvents();
          }
        },
        error: () => {
          if (this.pollAttempts >= 15) {
            this.stopPolling();
            this.analysisStage.set('TIMEOUT');
            this.analysisMessage.set(
              'Check the invoice register or notifications for the final status.',
            );
          }
        },
      });
    }, 1500);
  }

  private emitRefreshEvents(): void {
    window.dispatchEvent(new CustomEvent('invoiceiq:refresh-invoices'));
    window.dispatchEvent(new CustomEvent('invoiceiq:refresh-notifications'));
  }

  finishAndClose(): void {
    this.stopPolling();
    const res = this.uploadedResult();
    if (res) {
      this.uploaded.emit(res);
    } else {
      this.closed.emit();
    }
  }

  openUploadedInvoice(invoiceId: string): void {
    this.finishAndClose();
    void this.router.navigate(['/invoices', invoiceId]);
  }
}
