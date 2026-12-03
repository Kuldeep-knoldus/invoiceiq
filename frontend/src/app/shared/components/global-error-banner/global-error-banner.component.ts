import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { GlobalErrorService } from '../../../core/errors/global-error.service';

@Component({
  selector: 'app-global-error-banner',
  standalone: true,
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (errorService.errors().length > 0) {
      <div
        class="fixed top-4 right-4 z-[100] flex flex-col gap-2 w-full max-w-sm pointer-events-none px-4 sm:px-0"
        aria-live="assertive">
        @for (err of errorService.errors(); track err.id) {
          <div
            class="pointer-events-auto rounded-xl border border-error/30 bg-error-container text-on-error-container shadow-lg px-4 py-3 flex items-start justify-between gap-3"
            role="alert">
            <div class="flex items-start gap-2.5 min-w-0">
              <span class="material-symbols-outlined text-[20px] shrink-0 mt-0.5" aria-hidden="true"
                >error</span
              >
              <div class="min-w-0">
                <div class="font-semibold text-sm">{{ err.title }}</div>
                <div class="text-xs mt-0.5 break-words">{{ err.message }}</div>
              </div>
            </div>
            <button
              type="button"
              class="p-0.5 rounded hover:bg-error/15 cursor-pointer shrink-0"
              aria-label="Dismiss error"
              (click)="errorService.dismiss(err.id)">
              <span class="material-symbols-outlined text-[18px]" aria-hidden="true">close</span>
            </button>
          </div>
        }
      </div>
    }
  `,
})
export class GlobalErrorBannerComponent {
  readonly errorService = inject(GlobalErrorService);
}
