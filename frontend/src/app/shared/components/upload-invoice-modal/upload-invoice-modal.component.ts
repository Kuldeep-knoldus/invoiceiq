import { HttpClient } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, OnInit, inject, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { extractApiErrorMessage } from '../../../core/api/api-error.util';
import { InvoiceUploadResult, PageResponse, Vendor } from '../../../core/api/api.models';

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
    <div class="fixed inset-0 z-50 bg-black/45 flex items-center justify-center p-4" (click)="closed.emit()">
      <div
        class="w-full max-w-md bg-surface-lowest border border-outline-variant rounded-xl shadow-xl overflow-hidden"
        role="dialog"
        aria-modal="true"
        aria-labelledby="upload-title"
        (click)="$event.stopPropagation()"
      >
        <header class="flex items-start justify-between px-5 py-4 border-b border-outline-variant/50">
          <div>
            <h2 id="upload-title" class="m-0 font-display text-lg font-semibold">Upload Invoice</h2>
            <p class="m-0 mt-0.5 text-xs text-on-surface-variant">Supported: PDF, PNG, JPEG, WEBP, GIF, BMP, TIFF, HEIC (max 20 MB)</p>
          </div>
          <button
            type="button"
            class="p-1 rounded-lg text-on-surface-variant hover:text-on-surface hover:bg-surface-low cursor-pointer"
            aria-label="Close"
            (click)="closed.emit()"
          >
            <span class="material-symbols-outlined">close</span>
          </button>
        </header>

        <div class="p-5 flex flex-col gap-4">
          @if (errorMessage()) {
            <div class="iq-alert-error" role="alert">{{ errorMessage() }}</div>
          }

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
              <div class="p-3.5 rounded-lg border border-primary/40 bg-primary/5 flex items-center justify-between gap-3">
                <div class="flex items-center gap-2.5 min-w-0">
                  <span class="material-symbols-outlined text-primary text-[22px] shrink-0" aria-hidden="true">description</span>
                  <div class="min-w-0">
                    <p class="m-0 text-xs font-semibold text-on-surface truncate">{{ file.name }}</p>
                    <p class="m-0 font-mono text-[11px] text-on-surface-variant">{{ formatSize(file.size) }}</p>
                  </div>
                </div>
                <button
                  type="button"
                  class="p-1 rounded text-on-surface-variant hover:text-error cursor-pointer shrink-0"
                  aria-label="Remove selected file"
                  (click)="clearFile()"
                >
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
                (drop)="onDrop($event)"
              >
                <span class="material-symbols-outlined text-primary text-[28px]" aria-hidden="true">cloud_upload</span>
                <span class="text-[13px] font-medium text-on-surface">
                  Click to choose a file or drag &amp; drop
                </span>
                <span class="text-xs text-on-surface-variant">PDF, PNG, JPEG, WEBP, GIF, BMP, TIFF, or HEIC up to 20 MB</span>
              </label>
            }

            <input
              id="invoice-file-input"
              type="file"
              class="sr-only"
              accept=".pdf,.jpg,.jpeg,.png,.webp,.gif,.bmp,.tif,.tiff,.heic,.heif,application/pdf,image/jpeg,image/png,image/webp,image/gif,image/bmp,image/tiff,image/heic,image/heif"
              (change)="onFileSelected($event)"
            />

            @if (fileError()) {
              <p class="m-0 mt-1.5 text-xs text-error" role="alert">{{ fileError() }}</p>
            }
          </div>
        </div>

        <footer class="px-5 py-3.5 bg-surface-low border-t border-outline-variant/50 flex justify-end gap-2">
          <button type="button" class="iq-btn iq-btn-secondary" (click)="closed.emit()">Cancel</button>
          <button
            type="button"
            class="iq-btn iq-btn-primary"
            [disabled]="submitting()"
            (click)="submit()"
          >
            <span class="material-symbols-outlined" aria-hidden="true">upload_file</span>
            <span>{{ submitting() ? 'Uploading...' : 'Upload & Queue' }}</span>
          </button>
        </footer>
      </div>
    </div>
  `,
})
export class UploadInvoiceModalComponent implements OnInit {
  private readonly http = inject(HttpClient);

  readonly closed = output<void>();
  readonly uploaded = output<InvoiceUploadResult>();

  readonly vendors = signal<Vendor[]>([]);
  readonly selectedFile = signal<File | null>(null);
  readonly dragging = signal(false);
  readonly submitting = signal(false);
  readonly fileError = signal<string | null>(null);
  readonly errorMessage = signal<string | null>(null);
  selectedVendorId = '';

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
          this.uploaded.emit(result);
        },
        error: (err) => {
          this.submitting.set(false);
          this.errorMessage.set(extractApiErrorMessage(err, 'Failed to upload invoice'));
        },
      });
  }
}
