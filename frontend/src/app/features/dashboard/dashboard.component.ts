import { HttpClient } from '@angular/common/http';
import {
  ChangeDetectionStrategy,
  Component,
  OnDestroy,
  OnInit,
  inject,
  signal,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { extractApiErrorMessage } from '../../core/api/api-error.util';
import {
  DashboardSummary,
  InvoiceStatus,
  InvoiceSummary,
  PageResponse,
} from '../../core/api/api.models';
import { EmptyStateComponent } from '../../shared/components/empty-state/empty-state.component';
import { MoneyDisplayComponent } from '../../shared/components/money-display/money-display.component';
import { StatusBadgeComponent } from '../../shared/components/status-badge/status-badge.component';

@Component({
  selector: 'app-dashboard',
  standalone: true,
  imports: [
    FormsModule,
    RouterLink,
    StatusBadgeComponent,
    MoneyDisplayComponent,
    EmptyStateComponent,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="flex flex-col gap-5">
      <header class="flex justify-between items-end gap-3 flex-wrap">
        <div>
          <h1 class="m-0 font-display text-[26px] font-semibold">Operational Dashboard</h1>
          @if (dashboard()) {
            <p class="m-0 mt-1 flex gap-2 text-xs text-on-surface-variant">
              <span>{{ dashboard()!.fromDate }} to {{ dashboard()!.toDate }}</span>
              <span aria-hidden="true">·</span>
              <span>Derived from persisted tenant records</span>
            </p>
          }
        </div>
        <div class="flex items-end gap-2 flex-wrap">
          <div>
            <label class="iq-label" for="dash-from">From</label>
            <input id="dash-from" type="date" class="iq-input" [(ngModel)]="fromDate" />
          </div>
          <div>
            <label class="iq-label" for="dash-to">To</label>
            <input id="dash-to" type="date" class="iq-input" [(ngModel)]="toDate" />
          </div>
          <button type="button" class="iq-btn iq-btn-secondary" (click)="loadAll()">
            Apply Range
          </button>
          <button
            type="button"
            class="iq-btn iq-btn-secondary"
            (click)="loadAll()"
            title="Refresh dashboard and invoices">
            <span class="material-symbols-outlined text-[18px]" aria-hidden="true">refresh</span>
            <span>Refresh</span>
          </button>
        </div>
      </header>

      @if (dashboard()) {
        <section
          class="grid grid-cols-1 sm:grid-cols-2 xl:grid-cols-4 gap-4"
          aria-label="Invoice status summary">
          <div
            class="iq-card cursor-pointer hover:border-primary flex flex-col gap-2.5 transition-colors"
            role="button"
            tabindex="0"
            (click)="selectStatus('')">
            <span class="text-xs font-medium text-on-surface-variant">Total Invoices</span>
            <strong class="font-display text-[26px] font-semibold tabular-nums">{{
              dashboard()!.totalInvoiceCount
            }}</strong>
          </div>
          @for (item of dashboard()!.statusBreakdown; track item.status + item.currencyCode) {
            <div
              class="iq-card cursor-pointer hover:border-primary flex flex-col gap-2.5 transition-colors"
              role="button"
              tabindex="0"
              (click)="selectStatus(item.status)">
              <div><app-status-badge [status]="item.status" /></div>
              <div class="flex items-baseline justify-between gap-2">
                <strong class="font-display text-[26px] font-semibold tabular-nums">{{
                  item.count
                }}</strong>
                <app-money-display [amount]="item.totalAmount" [currencyCode]="item.currencyCode" />
              </div>
            </div>
          }
        </section>
      }

      <section class="iq-card flex flex-wrap items-end gap-3">
        <div class="min-w-[200px] flex-1 max-w-[280px]">
          <label class="iq-label" for="filter-status">Status</label>
          <select
            id="filter-status"
            class="iq-select"
            [(ngModel)]="statusFilter"
            (ngModelChange)="loadInvoices()">
            <option value="">All Statuses</option>
            @for (s of allStatuses; track s) {
              <option [value]="s">{{ s }}</option>
            }
          </select>
        </div>
        <div class="min-w-[200px] flex-1 max-w-[280px]">
          <label class="iq-label" for="filter-number">Invoice Number</label>
          <input
            id="filter-number"
            type="text"
            class="iq-input font-mono"
            placeholder="Search invoice #..."
            [(ngModel)]="invoiceNumberFilter"
            (keyup.enter)="loadInvoices()" />
        </div>
        <div>
          <button type="button" class="iq-btn iq-btn-secondary" (click)="loadInvoices()">
            Apply
          </button>
        </div>
      </section>

      @if (errorMessage()) {
        <app-empty-state
          title="Unable to load invoices"
          [message]="errorMessage()!"
          [isError]="true"
          [retryable]="true"
          (retry)="loadAll()" />
      } @else if (loading()) {
        <div class="iq-card">Loading invoice register...</div>
      } @else if (invoices().length === 0) {
        <app-empty-state
          title="No invoices found"
          message="Upload a PDF, JPEG, or PNG invoice using the Upload Invoice button to start processing."
          icon="description" />
      } @else {
        <div class="iq-table-wrap">
          <table class="iq-table">
            <thead>
              <tr>
                <th>Invoice #</th>
                <th>Status</th>
                <th>Invoice Date</th>
                <th>Due Date</th>
                <th>Total Amount</th>
                <th>Created</th>
                <th>Action</th>
              </tr>
            </thead>
            <tbody>
              @for (inv of invoices(); track inv.id) {
                <tr>
                  <td class="font-mono">{{ inv.invoiceNumber || 'Pending extraction' }}</td>
                  <td><app-status-badge [status]="inv.status" /></td>
                  <td>{{ inv.invoiceDate || '—' }}</td>
                  <td>{{ inv.dueDate || '—' }}</td>
                  <td>
                    <app-money-display
                      [amount]="inv.totalAmount"
                      [currencyCode]="inv.currencyCode" />
                  </td>
                  <td class="font-mono">{{ inv.createdAt.slice(0, 10) }}</td>
                  <td>
                    <a
                      [routerLink]="['/invoices', inv.id]"
                      class="iq-btn iq-btn-secondary no-underline"
                      >Inspect</a
                    >
                  </td>
                </tr>
              }
            </tbody>
          </table>
        </div>
      }
    </div>
  `,
})
export class DashboardComponent implements OnInit, OnDestroy {
  private readonly http = inject(HttpClient);

  readonly dashboard = signal<DashboardSummary | null>(null);
  readonly invoices = signal<InvoiceSummary[]>([]);
  readonly loading = signal(true);
  readonly errorMessage = signal<string | null>(null);

  statusFilter = '';
  invoiceNumberFilter = '';
  fromDate = '';
  toDate = '';

  readonly allStatuses: InvoiceStatus[] = [
    'UPLOADED',
    'QUEUED',
    'PROCESSING',
    'EXTRACTED',
    'VALIDATING',
    'NEEDS_REVIEW',
    'READY_FOR_APPROVAL',
    'PENDING_APPROVAL',
    'APPROVED',
    'REJECTED',
    'FAILED',
    'CANCELLED',
  ];

  private readonly onRefresh = () => this.loadAll();
  private pollTimer: ReturnType<typeof setInterval> | null = null;

  ngOnInit(): void {
    window.addEventListener('invoiceiq:refresh-invoices', this.onRefresh);
    this.loadAll();
  }

  ngOnDestroy(): void {
    window.removeEventListener('invoiceiq:refresh-invoices', this.onRefresh);
    this.stopPolling();
  }

  private syncPolling(items: InvoiceSummary[]): void {
    const hasInFlight = items.some(
      (i) => i.status === 'UPLOADED' || i.status === 'QUEUED' || i.status === 'PROCESSING',
    );
    if (hasInFlight && !this.pollTimer) {
      this.pollTimer = setInterval(() => this.loadAll(), 4000);
    } else if (!hasInFlight && this.pollTimer) {
      this.stopPolling();
    }
  }

  private stopPolling(): void {
    if (this.pollTimer) {
      clearInterval(this.pollTimer);
      this.pollTimer = null;
    }
  }

  loadAll(): void {
    const params: Record<string, string> = {};
    if (this.fromDate) {
      params['fromDate'] = this.fromDate;
    }
    if (this.toDate) {
      params['toDate'] = this.toDate;
    }
    this.http.get<DashboardSummary>('/api/v1/analytics/dashboard', { params }).subscribe({
      next: (summary) => {
        this.dashboard.set(summary);
        if (!this.fromDate) {
          this.fromDate = summary.fromDate;
        }
        if (!this.toDate) {
          this.toDate = summary.toDate;
        }
      },
      error: () => {
        /* Dashboard summary optional if register loads */
      },
    });
    this.loadInvoices();
  }

  selectStatus(status: string): void {
    this.statusFilter = status;
    this.loadInvoices();
  }

  loadInvoices(): void {
    this.loading.set(true);
    this.errorMessage.set(null);
    const params: Record<string, string> = { size: '50' };
    if (this.statusFilter) {
      params['status'] = this.statusFilter;
    }
    if (this.invoiceNumberFilter.trim()) {
      params['invoiceNumber'] = this.invoiceNumberFilter.trim();
    }

    this.http.get<PageResponse<InvoiceSummary>>('/api/v1/invoices', { params }).subscribe({
      next: (page) => {
        this.invoices.set(page.content);
        this.loading.set(false);
        this.syncPolling(page.content);
      },
      error: (err) => {
        this.loading.set(false);
        this.errorMessage.set(extractApiErrorMessage(err, 'Failed to load invoices'));
      },
    });
  }
}
