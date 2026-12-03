import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';

@Component({
  selector: 'app-empty-state',
  standalone: true,
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div
      class="flex flex-col items-center justify-center text-center gap-2 py-10 px-6 rounded-xl border border-dashed text-on-surface-variant"
      [class]="
        isError() ? 'bg-[#fff8f7] border-error/35' : 'bg-surface-lowest border-outline-variant'
      ">
      <span
        class="material-symbols-outlined text-[32px]"
        [class]="isError() ? 'text-error' : 'text-primary'"
        aria-hidden="true">
        {{ isError() ? 'error_outline' : icon() }}
      </span>
      <h3 class="m-0 font-display text-base font-semibold text-on-surface">{{ title() }}</h3>
      @if (message()) {
        <p class="m-0 max-w-md text-[13px]">{{ message() }}</p>
      }
      @if (retryable()) {
        <button type="button" class="iq-btn iq-btn-secondary mt-1" (click)="retry.emit()">
          <span class="material-symbols-outlined" aria-hidden="true">refresh</span>
          <span>Retry</span>
        </button>
      }
    </div>
  `,
})
export class EmptyStateComponent {
  readonly title = input.required<string>();
  readonly message = input<string>('');
  readonly icon = input<string>('inbox');
  readonly isError = input<boolean>(false);
  readonly retryable = input<boolean>(false);
  readonly retry = output<void>();
}
