import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';

@Component({
  selector: 'app-status-badge',
  standalone: true,
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <span
      class="inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full text-[11px] font-semibold tracking-wide leading-4 whitespace-nowrap"
      [class]="toneClasses()"
    >
      <span class="material-symbols-outlined text-[14px]" aria-hidden="true">{{ icon() }}</span>
      <span>{{ label() }}</span>
    </span>
  `,
})
export class StatusBadgeComponent {
  readonly status = input.required<string>();

  readonly label = computed(() => this.status().replaceAll('_', ' '));

  readonly tone = computed<'success' | 'warning' | 'info' | 'error' | 'neutral'>(() => {
    switch (this.status()) {
      case 'APPROVED':
      case 'MATCHED':
      case 'ACTIVE':
      case 'COMPLETED':
        return 'success';
      case 'NEEDS_REVIEW':
      case 'PENDING_APPROVAL':
      case 'PENDING':
      case 'PARTIALLY_MATCHED':
      case 'OUT_OF_TOLERANCE':
        return 'warning';
      case 'READY_FOR_APPROVAL':
      case 'QUEUED':
      case 'PROCESSING':
      case 'EXTRACTED':
      case 'VALIDATING':
      case 'UPLOADED':
        return 'info';
      case 'FAILED':
      case 'REJECTED':
      case 'UNMATCHED':
        return 'error';
      default:
        return 'neutral';
    }
  });

  readonly toneClasses = computed(() => {
    switch (this.tone()) {
      case 'success':
        return 'bg-success-container text-on-success-container';
      case 'warning':
        return 'bg-warning-container text-on-warning-container';
      case 'info':
        return 'bg-info-container text-on-info-container';
      case 'error':
        return 'bg-error-container text-on-error-container';
      default:
        return 'bg-surface-container text-on-surface-variant';
    }
  });

  readonly icon = computed(() => {
    switch (this.tone()) {
      case 'success':
        return 'check_circle';
      case 'warning':
        return 'rate_review';
      case 'info':
        return 'hourglass_top';
      case 'error':
        return 'error';
      default:
        return 'cancel';
    }
  });
}
