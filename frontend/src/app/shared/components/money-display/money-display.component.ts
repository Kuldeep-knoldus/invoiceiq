import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';

@Component({
  selector: 'app-money-display',
  standalone: true,
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `<span class="font-mono tabular-nums">{{ formatted() }}</span>`,
})
export class MoneyDisplayComponent {
  readonly amount = input<number | null | undefined>(null);
  readonly currencyCode = input<string | null | undefined>(null);

  readonly formatted = computed(() => {
    const val = this.amount();
    const currency = this.currencyCode();
    if (val === null || val === undefined) {
      return '-';
    }
    if (!currency) {
      return val.toFixed(2);
    }
    const locale = currency.toUpperCase() === 'INR' ? 'en-IN' : 'en-US';
    return new Intl.NumberFormat(locale, {
      style: 'currency',
      currency: currency.toUpperCase(),
      minimumFractionDigits: 2,
      maximumFractionDigits: 2,
    }).format(val);
  });
}
