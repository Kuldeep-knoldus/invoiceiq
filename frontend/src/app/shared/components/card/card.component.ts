import { ChangeDetectionStrategy, Component, input } from '@angular/core';

@Component({
  selector: 'app-card',
  standalone: true,
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="iq-card" [class]="extraClass()">
      @if (title() || subtitle()) {
        <div class="flex items-start justify-between gap-3 flex-wrap mb-3">
          <div class="min-w-0">
            @if (title()) {
              <h2 class="m-0 font-display text-sm font-semibold text-on-surface">{{ title() }}</h2>
            }
            @if (subtitle()) {
              <p class="m-0 mt-0.5 text-[11px] text-on-surface-variant">{{ subtitle() }}</p>
            }
          </div>
          <div class="flex items-center gap-2 flex-wrap">
            <ng-content select="[card-actions]" />
          </div>
        </div>
      }
      <ng-content />
    </section>
  `,
})
export class CardComponent {
  readonly title = input<string>();
  readonly subtitle = input<string>();
  readonly extraClass = input<string>('');
}
