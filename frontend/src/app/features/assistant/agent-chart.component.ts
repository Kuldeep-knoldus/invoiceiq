import { ChangeDetectionStrategy, Component, computed, input, signal } from '@angular/core';
import { StatusAggregate } from '../../core/api/api.models';
import { MoneyDisplayComponent } from '../../shared/components/money-display/money-display.component';

interface ChartSlice {
  key: string;
  label: string;
  currencyCode: string;
  count: number;
  totalAmount: number;
  percent: number;
  color: string;
  dashArray: string;
  dashOffset: number;
}

const CIRCUMFERENCE = 2 * Math.PI * 44;

@Component({
  selector: 'app-agent-chart',
  standalone: true,
  imports: [MoneyDisplayComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div
      class="rounded-xl border border-outline-variant bg-surface-low/50 p-3.5 grid grid-cols-1 md:grid-cols-12 gap-4 items-center">
      <!-- Donut Chart -->
      <div class="md:col-span-5 flex items-center justify-center relative">
        <svg viewBox="0 0 120 120" class="w-36 h-36 -rotate-90" role="img" aria-label="Invoice status breakdown chart">
          <circle
            cx="60"
            cy="60"
            r="44"
            fill="none"
            stroke="currentColor"
            class="text-surface-container"
            stroke-width="14" />
          @for (slice of slices(); track slice.key) {
            <circle
              cx="60"
              cy="60"
              r="44"
              fill="none"
              [attr.stroke]="slice.color"
              [attr.stroke-width]="activeKey() === slice.key ? 17 : 14"
              [attr.stroke-dasharray]="slice.dashArray"
              [attr.stroke-dashoffset]="slice.dashOffset"
              class="transition-all duration-200 cursor-pointer"
              (mouseenter)="activeKey.set(slice.key)"
              (mouseleave)="activeKey.set(null)" />
          }
        </svg>
        <div class="absolute inset-0 flex flex-col items-center justify-center pointer-events-none text-center px-3">
          @if (activeSlice(); as active) {
            <span class="font-display text-lg font-bold leading-tight text-on-surface">{{ active.count }}</span>
            <span class="text-[10px] font-medium text-on-surface-variant leading-tight truncate max-w-[78px]">
              {{ active.label }}
            </span>
          } @else {
            <span class="font-display text-lg font-bold leading-tight text-on-surface">{{ totalCount() }}</span>
            <span class="text-[10px] font-medium text-on-surface-variant">
              {{ totalCount() === 1 ? 'Invoice' : 'Invoices' }}
            </span>
          }
        </div>
      </div>

      <!-- Bar Breakdown & Legend -->
      <div class="md:col-span-7 flex flex-col gap-2">
        @for (slice of slices(); track slice.key) {
          <div
            class="flex flex-col gap-1 px-2.5 py-1.5 rounded-lg transition-colors cursor-pointer"
            [class.bg-surface-lowest]="activeKey() === slice.key"
            (mouseenter)="activeKey.set(slice.key)"
            (mouseleave)="activeKey.set(null)">
            <div class="flex items-center justify-between gap-2 text-xs">
              <div class="flex items-center gap-2 min-w-0">
                <span class="w-2.5 h-2.5 rounded-full shrink-0" [style.background-color]="slice.color"></span>
                <span class="font-medium text-on-surface truncate">{{ slice.label }}</span>
                <span class="font-mono text-[10px] text-on-surface-variant">({{ slice.currencyCode }})</span>
              </div>
              <div class="flex items-center gap-2.5 shrink-0 font-mono text-[11px]">
                <span class="text-on-surface-variant">{{ slice.count }} ({{ slice.percent }}%)</span>
                <span class="font-semibold text-on-surface">
                  <app-money-display [amount]="slice.totalAmount" [currencyCode]="slice.currencyCode" />
                </span>
              </div>
            </div>
            <div class="w-full h-1.5 rounded-full bg-surface-container overflow-hidden">
              <div
                class="h-full rounded-full transition-all duration-300"
                [style.width.%]="slice.percent"
                [style.background-color]="slice.color"></div>
            </div>
          </div>
        }
      </div>
    </div>
  `,
})
export class AgentChartComponent {
  readonly data = input.required<StatusAggregate[]>();
  readonly activeKey = signal<string | null>(null);

  readonly totalCount = computed(() => this.data().reduce((sum, row) => sum + row.count, 0));

  readonly slices = computed<ChartSlice[]>(() => {
    const rows = this.data();
    const total = this.totalCount();
    if (total === 0) {
      return [];
    }

    let cumulativeLength = 0;
    return rows.map((row) => {
      const ratio = row.count / total;
      const segmentLength = ratio * CIRCUMFERENCE;
      const slice: ChartSlice = {
        key: `${row.status}-${row.currencyCode}`,
        label: humanizeStatusLabel(row.status),
        currencyCode: row.currencyCode,
        count: row.count,
        totalAmount: row.totalAmount,
        percent: Math.round(ratio * 100),
        color: statusColor(row.status),
        dashArray: `${segmentLength} ${CIRCUMFERENCE - segmentLength}`,
        dashOffset: -cumulativeLength,
      };
      cumulativeLength += segmentLength;
      return slice;
    });
  });

  readonly activeSlice = computed(() => {
    const key = this.activeKey();
    if (!key) {
      return null;
    }
    return this.slices().find((s) => s.key === key) ?? null;
  });
}

function humanizeStatusLabel(status: string): string {
  return status
    .toLowerCase()
    .split('_')
    .map((part) => part.charAt(0).toUpperCase() + part.slice(1))
    .join(' ');
}

function statusColor(status: string): string {
  switch (status) {
    case 'APPROVED':
      return '#10b981';
    case 'NEEDS_REVIEW':
      return '#f59e0b';
    case 'PENDING_APPROVAL':
    case 'READY_FOR_APPROVAL':
      return '#0ea5e9';
    case 'FAILED':
    case 'REJECTED':
      return '#ef4444';
    case 'CANCELLED':
      return '#64748b';
    default:
      return '#6366f1';
  }
}
