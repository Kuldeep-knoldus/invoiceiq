import { HttpClient } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { extractApiErrorMessage } from '../../core/api/api-error.util';
import { AssistantResponse } from '../../core/api/api.models';
import { MoneyDisplayComponent } from '../../shared/components/money-display/money-display.component';
import { StatusBadgeComponent } from '../../shared/components/status-badge/status-badge.component';

@Component({
  selector: 'app-assistant',
  standalone: true,
  imports: [FormsModule, StatusBadgeComponent, MoneyDisplayComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="flex flex-col gap-4">
      <header>
        <h1 class="m-0 font-display text-[26px] font-semibold">Financial Q&amp;A Assistant</h1>
        <p class="m-0 mt-1 text-xs text-on-surface-variant">
          Answers are strictly derived from tenant-scoped backend queries with explicit date ranges.
        </p>
      </header>

      @if (errorMessage()) {
        <div class="iq-alert-error">{{ errorMessage() }}</div>
      }

      <section class="iq-card flex flex-col gap-3.5">
        <div class="grid grid-cols-1 md:grid-cols-4 gap-3">
          <div class="md:col-span-2">
            <label class="iq-label" for="qa-question"
              >Ask a question about your organization's invoices</label
            >
            <input
              id="qa-question"
              type="text"
              class="iq-input"
              [(ngModel)]="question"
              placeholder="e.g., Summarize invoice counts and totals by status this month"
              (keyup.enter)="ask()" />
          </div>
          <div>
            <label class="iq-label" for="qa-from">From Date</label>
            <input id="qa-from" type="date" class="iq-input" [(ngModel)]="fromDate" />
          </div>
          <div>
            <label class="iq-label" for="qa-to">To Date</label>
            <input id="qa-to" type="date" class="iq-input" [(ngModel)]="toDate" />
          </div>
        </div>
        <div>
          <button
            type="button"
            class="iq-btn iq-btn-primary"
            [disabled]="!question.trim() || loading()"
            (click)="ask()">
            {{ loading() ? 'Querying...' : 'Ask Assistant' }}
          </button>
        </div>
      </section>

      @if (response(); as res) {
        <section class="iq-card flex flex-col gap-3.5">
          <div
            class="flex justify-between flex-wrap gap-2 font-mono text-[11px] text-on-surface-variant">
            <span>Range: {{ res.appliedFromDate }} → {{ res.appliedToDate }}</span>
            <span>Tools: {{ res.toolsUsed.join(', ') }}</span>
          </div>
          <p class="m-0 text-sm leading-6">{{ res.answer }}</p>

          @if (res.data.length > 0) {
            <div class="iq-table-wrap">
              <table class="iq-table">
                <thead>
                  <tr>
                    <th>Status</th>
                    <th>Currency</th>
                    <th>Count</th>
                    <th>Total Amount</th>
                  </tr>
                </thead>
                <tbody>
                  @for (row of res.data; track row.status + row.currencyCode) {
                    <tr>
                      <td><app-status-badge [status]="row.status" /></td>
                      <td class="font-mono">{{ row.currencyCode }}</td>
                      <td class="font-mono tabular-nums">{{ row.count }}</td>
                      <td>
                        <app-money-display
                          [amount]="row.totalAmount"
                          [currencyCode]="row.currencyCode" />
                      </td>
                    </tr>
                  }
                </tbody>
              </table>
            </div>
          }
        </section>
      }
    </div>
  `,
})
export class AssistantComponent {
  private readonly http = inject(HttpClient);

  question = 'Summarize invoice counts and totals by status';
  fromDate = '';
  toDate = '';

  readonly loading = signal(false);
  readonly errorMessage = signal<string | null>(null);
  readonly response = signal<AssistantResponse | null>(null);

  ask(): void {
    if (!this.question.trim() || this.loading()) {
      return;
    }
    this.loading.set(true);
    this.errorMessage.set(null);
    this.http
      .post<AssistantResponse>('/api/v1/assistant/query', {
        question: this.question.trim(),
        fromDate: this.fromDate || null,
        toDate: this.toDate || null,
      })
      .subscribe({
        next: (res) => {
          this.response.set(res);
          this.loading.set(false);
        },
        error: (err) => {
          this.loading.set(false);
          this.errorMessage.set(extractApiErrorMessage(err, 'Assistant query failed'));
        },
      });
  }
}
