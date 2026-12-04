import { ChangeDetectionStrategy, Component, input } from '@angular/core';

@Component({
  selector: 'app-page-header',
  standalone: true,
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <header class="flex justify-between items-center gap-3 flex-wrap">
      <div class="min-w-0">
        @if (badge()) {
          <span
            class="inline-block font-mono text-[10px] uppercase tracking-wider px-2 py-0.5 rounded-md bg-emerald-500/15 text-emerald-700 font-semibold mb-1">
            {{ badge() }}
          </span>
        }
        <h1 class="m-0 font-display text-[22px] font-semibold tracking-tight text-on-surface">
          {{ title() }}
        </h1>
        @if (subtitle()) {
          <p class="m-0 mt-0.5 text-xs text-on-surface-variant">{{ subtitle() }}</p>
        }
      </div>
      <div class="flex items-center gap-2 flex-wrap">
        <ng-content />
      </div>
    </header>
  `,
})
export class PageHeaderComponent {
  readonly title = input.required<string>();
  readonly subtitle = input<string>();
  readonly badge = input<string>();
}
