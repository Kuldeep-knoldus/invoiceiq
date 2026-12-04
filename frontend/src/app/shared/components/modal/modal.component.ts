import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';

@Component({
  selector: 'app-modal',
  standalone: true,
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: {
    '(document:keydown.escape)': 'closed.emit()',
  },
  template: `
    <div
      class="fixed inset-0 z-50 bg-black/50 flex items-center justify-center p-4"
      role="dialog"
      aria-modal="true"
      [attr.aria-label]="title()"
      (click)="closed.emit()">
      <div
        class="bg-surface-lowest border border-outline-variant rounded-2xl shadow-xl w-full max-h-[85vh] flex flex-col overflow-hidden"
        [class]="maxWidthClass()"
        (click)="$event.stopPropagation()">
        <header class="px-5 py-3.5 border-b border-outline-variant flex items-center justify-between gap-3">
          <div class="min-w-0">
            <h2 class="m-0 font-display text-base font-semibold text-on-surface">{{ title() }}</h2>
            @if (subtitle()) {
              <p class="m-0 text-xs text-on-surface-variant">{{ subtitle() }}</p>
            }
          </div>
          <button type="button" class="iq-btn iq-btn-secondary py-1.5 px-3 text-xs shrink-0" (click)="closed.emit()">
            Close
          </button>
        </header>

        <div class="p-4 overflow-y-auto flex flex-col gap-3">
          <ng-content />
        </div>
      </div>
    </div>
  `,
})
export class ModalComponent {
  readonly title = input.required<string>();
  readonly subtitle = input<string>();
  readonly maxWidthClass = input<string>('max-w-3xl');
  readonly closed = output<void>();
}
