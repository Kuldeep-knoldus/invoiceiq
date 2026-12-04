import { HttpClient } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, OnDestroy, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { extractApiErrorMessage } from '../../core/api/api-error.util';
import { DashboardSummary, InvoiceStatus, InvoiceSummary, PageResponse } from '../../core/api/api.models';
import { DataTableComponent } from '../../shared/components/data-table/data-table.component';
import { EmptyStateComponent } from '../../shared/components/empty-state/empty-state.component';
import { MoneyDisplayComponent } from '../../shared/components/money-display/money-display.component';
import { PageHeaderComponent } from '../../shared/components/page-header/page-header.component';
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
    DataTableComponent,
    PageHeaderComponent,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="flex flex-col gap-4">
      <app-page-header
        title="Invoices & Overview"
        [subtitle]="dashboard() ? dashboard()!.fromDate + ' → ' + dashboard()!.toDate : undefined">
        <button
          type="button"
          class="iq-btn iq-btn-secondary py-1.5 px-3 text-xs"
          (click)="loadAll()"
          title="Refresh dashboard and invoices">
          <span class="material-symbols-outlined text-[16px]" aria-hidden="true">refresh</span>
          <span>Refresh</span>
        </button>
      </app-page-header>

      @if (dashboard(); as d) {
        <section class="grid grid-cols-2 lg:grid-cols-4 gap-3" aria-label="Invoice summary">
          <button
            type="button"
            class="iq-card text-left cursor-pointer hover:border-primary transition-colors p-3.5 flex flex-col gap-1"
            [class.border-primary]="statusFilter === ''"
            (click)="selectStatus('')">
            <span class="text-xs text-on-surface-variant font-medium">Total Invoices</span>
            <strong class="font-display text-2xl font-semibold tabular-nums">{{ d.totalInvoiceCount }}</strong>
          </button>

          <button
            type="button"
            class="iq-card text-left cursor-pointer hover:border-primary transition-colors p-3.5 flex flex-col gap-1"
            [class.border-primary]="statusFilter === 'NEEDS_REVIEW'"
            (click)="selectStatus('NEEDS_REVIEW')">
            <span class="text-xs text-on-surface-variant font-medium">Needs Review</span>
            <strong class="font-display text-2xl font-semibold tabular-nums text-warning">{{
              countByStatuses(['NEEDS_REVIEW'])
            }}</strong>
          </button>

          <button
            type="button"
            class="iq-card text-left cursor-pointer hover:border-primary transition-colors p-3.5 flex flex-col gap-1"
            [class.border-primary]="statusFilter === 'PENDING_APPROVAL'"
            (click)="selectStatus('PENDING_APPROVAL')">
            <span class="text-xs text-on-surface-variant font-medium">Pending Approval</span>
            <strong class="font-display text-2xl font-semibold tabular-nums text-info">{{
              countByStatuses(['PENDING_APPROVAL', 'READY_FOR_APPROVAL'])
            }}</strong>
          </button>

          <button
            type="button"
            class="iq-card text-left cursor-pointer hover:border-primary transition-colors p-3.5 flex flex-col gap-1"
            [class.border-primary]="statusFilter === 'APPROVED'"
            (click)="selectStatus('APPROVED')">
            <span class="text-xs text-on-surface-variant font-medium">Approved</span>
            <strong class="font-display text-2xl font-semibold tabular-nums text-success">{{
              countByStatuses(['APPROVED'])
            }}</strong>
          </button>
        </section>
      }

      <section class="iq-card p-3 flex flex-wrap items-center gap-2.5">
        <input
          id="filter-number"
          type="text"
          class="iq-input font-mono flex-1 min-w-[180px]"
          placeholder="Search invoice #..."
          aria-label="Search invoice number"
          [(ngModel)]="invoiceNumberFilter"
          (keyup.enter)="loadInvoices()" />
        <select
          id="filter-status"
          class="iq-select w-auto min-w-[160px]"
          aria-label="Filter by status"
          [(ngModel)]="statusFilter"
          (ngModelChange)="loadInvoices()">
          <option value="">All Statuses</option>
          @for (s of allStatuses; track s) {
            <option [value]="s">{{ s }}</option>
          }
        </select>
        <input id="dash-from" type="date" class="iq-input w-auto" aria-label="From date" [(ngModel)]="fromDate" />
        <input id="dash-to" type="date" class="iq-input w-auto" aria-label="To date" [(ngModel)]="toDate" />
        <button type="button" class="iq-btn iq-btn-secondary py-1.5 px-3 text-xs" (click)="loadAll()">Apply</button>
        <button
          type="button"
          class="iq-btn py-1.5 px-3 text-xs"
          [class.iq-btn-primary]="showInactive()"
          [class.iq-btn-secondary]="!showInactive()"
          (click)="showInactive.set(!showInactive())"
          title="Toggle Failed, Rejected, and Cancelled invoices">
          {{ showInactive() ? 'Hiding: Off' : 'Show Closed / Failed' }}
        </button>
        @if (hasFilters()) {
          <button type="button" class="iq-btn iq-btn-secondary py-1.5 px-3 text-xs" (click)="resetFilters()">
            Clear
          </button>
        }
      </section>

      @if (errorMessage()) {
        <app-empty-state
          title="Unable to load invoices"
          [message]="errorMessage()!"
          [isError]="true"
          [retryable]="true"
          (retry)="loadAll()" />
      } @else if (loading()) {
        <div class="iq-card text-sm text-on-surface-variant">Loading invoice register...</div>
      } @else if (visibleInvoices().length === 0) {
        <app-empty-state
          title="No invoices found"
          message="Upload an invoice or place a purchase order to start processing."
          icon="description" />
      } @else {
        <app-data-table>
          <tr table-head>
            <th>Invoice #</th>
            <th>Status</th>
            <th>Date</th>
            <th>Due</th>
            <th>Total</th>
            <th></th>
          </tr>
          <ng-container table-body>
            @for (inv of visibleInvoices(); track inv.id) {
              <tr>
                <td class="font-mono font-medium">
                  {{ inv.invoiceNumber || fallbackInvoiceNumbers().get(inv.id) }}
                </td>
                <td><app-status-badge [status]="inv.status" /></td>
                <td class="text-xs">{{ inv.invoiceDate || '—' }}</td>
                <td class="text-xs">{{ inv.dueDate || '—' }}</td>
                <td class="font-medium">
                  <app-money-display [amount]="inv.totalAmount" [currencyCode]="inv.currencyCode" />
                </td>
                <td class="text-right">
                  <a
                    [routerLink]="['/invoices', inv.id]"
                    class="iq-btn iq-btn-secondary py-1 px-2.5 text-xs no-underline"
                    >Open</a
                  >
                </td>
              </tr>
            }
          </ng-container>
        </app-data-table>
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

  readonly showInactive = signal(false);
  private readonly hiddenDefaultStatuses = new Set<InvoiceStatus>(['FAILED', 'REJECTED', 'CANCELLED']);
  readonly visibleInvoices = computed(() => {
    const list = this.invoices();
    if (this.showInactive() || this.statusFilter) {
      return list;
    }
    return list.filter((inv) => !this.hiddenDefaultStatuses.has(inv.status));
  });

  readonly hasFilters = computed(() => Boolean(this.statusFilter || this.invoiceNumberFilter.trim()));
  readonly fallbackInvoiceNumbers = computed(() => {
    const map = new Map<string, string>();
    let seq = 1;
    for (const inv of this.visibleInvoices()) {
      if (!inv.invoiceNumber) {
        map.set(inv.id, `INV-${String(seq++).padStart(3, '0')}`);
      }
    }
    return map;
  });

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

  countByStatuses(statuses: InvoiceStatus[]): number {
    const breakdown = this.dashboard()?.statusBreakdown ?? [];
    return breakdown.filter((item) => statuses.includes(item.status)).reduce((sum, item) => sum + item.count, 0);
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

  resetFilters(): void {
    this.statusFilter = '';
    this.invoiceNumberFilter = '';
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
