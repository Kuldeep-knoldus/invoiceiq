import { HttpClient } from '@angular/common/http';
import {
  ChangeDetectionStrategy,
  Component,
  OnInit,
  computed,
  inject,
  signal,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { extractApiErrorMessage } from '../../core/api/api-error.util';
import { PendingApprovalTask } from '../../core/api/api.models';
import { AuthService } from '../../core/auth/auth.service';
import { EmptyStateComponent } from '../../shared/components/empty-state/empty-state.component';
import { StatusBadgeComponent } from '../../shared/components/status-badge/status-badge.component';

@Component({
  selector: 'app-approvals',
  standalone: true,
  imports: [RouterLink, FormsModule, StatusBadgeComponent, EmptyStateComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="flex flex-col gap-4">
      <header class="flex justify-between items-center gap-3 flex-wrap">
        <div>
          <h1 class="m-0 font-display text-[26px] font-semibold">Approval Queue</h1>
          <p class="m-0 mt-1 text-xs text-on-surface-variant">
            Separation of duties is enforced server-side; uploaders cannot self-approve.
          </p>
        </div>
        <button type="button" class="iq-btn iq-btn-secondary" (click)="loadTasks()">
          <span class="material-symbols-outlined text-[18px]" aria-hidden="true">refresh</span>
          <span>Refresh</span>
        </button>
      </header>

      @if (errorMessage()) {
        <div class="iq-alert-error">{{ errorMessage() }}</div>
      }

      @if (loading()) {
        <div class="iq-card">Loading pending tasks...</div>
      } @else if (tasks().length === 0) {
        <app-empty-state
          title="No pending approval tasks"
          message="Invoices in READY_FOR_APPROVAL state can be submitted from their detail view."
          icon="approval" />
      } @else {
        <div class="flex flex-col gap-3">
          @for (task of tasks(); track task.taskId) {
            <article class="iq-card flex flex-col gap-3">
              <div class="flex justify-between items-center">
                <div>
                  <span class="font-mono font-medium">Task {{ task.taskId.slice(0, 8) }}</span>
                  <p class="m-0 mt-1 text-xs text-on-surface-variant">
                    Eligible Role: {{ task.assigneeRoleCode || 'MANAGER' }} · Step
                    {{ task.stepNumber }}
                  </p>
                </div>
                <div class="flex items-center gap-2">
                  @if (task.invoiceId) {
                    <a
                      [routerLink]="['/invoices', task.invoiceId]"
                      class="iq-btn iq-btn-secondary py-1 px-2.5 text-xs no-underline">
                      View Invoice
                    </a>
                  }
                  <app-status-badge [status]="task.status" />
                </div>
              </div>

              @if (canDecide()) {
                <div class="flex flex-wrap gap-2">
                  <input
                    type="text"
                    class="iq-input flex-1 min-w-[220px]"
                    placeholder="Decision reason (required for rejection)"
                    [(ngModel)]="reasons[task.taskId]" />
                  <button
                    type="button"
                    class="iq-btn iq-btn-primary"
                    (click)="decide(task.taskId, 'APPROVED')">
                    Approve
                  </button>
                  @if (isAdmin()) {
                    <button
                      type="button"
                      class="iq-btn iq-btn-secondary"
                      (click)="decide(task.taskId, 'APPROVED', true)">
                      Force Approve
                    </button>
                  }
                  <button
                    type="button"
                    class="iq-btn iq-btn-danger"
                    (click)="decide(task.taskId, 'REJECTED')">
                    Reject
                  </button>
                </div>
              } @else {
                <p class="m-0 text-xs text-on-surface-variant">
                  Read-only view (only ADMIN or MANAGER can record approval decisions).
                </p>
              }
            </article>
          }
        </div>
      }
    </div>
  `,
})
export class ApprovalsComponent implements OnInit {
  private readonly http = inject(HttpClient);
  private readonly auth = inject(AuthService);

  readonly canDecide = computed(() => this.auth.hasAnyRole('ADMIN', 'MANAGER'));
  readonly isAdmin = computed(() => this.auth.hasAnyRole('ADMIN'));

  readonly tasks = signal<PendingApprovalTask[]>([]);
  readonly loading = signal(true);
  readonly errorMessage = signal<string | null>(null);
  readonly reasons: Record<string, string> = {};

  ngOnInit(): void {
    this.loadTasks();
  }

  loadTasks(): void {
    this.loading.set(true);
    this.http.get<PendingApprovalTask[]>('/api/v1/approvals/pending').subscribe({
      next: (list) => {
        this.tasks.set(list);
        this.loading.set(false);
      },
      error: (err) => {
        this.loading.set(false);
        this.errorMessage.set(extractApiErrorMessage(err, 'Failed to load approval tasks'));
      },
    });
  }

  decide(taskId: string, decision: 'APPROVED' | 'REJECTED', forceOverride = false): void {
    this.errorMessage.set(null);
    const reason = (this.reasons[taskId] ?? '').trim();
    if ((decision === 'REJECTED' || forceOverride) && !reason) {
      this.errorMessage.set(
        forceOverride
          ? 'Override reason is required for ADMIN force approval.'
          : 'Rejection reason is required.',
      );
      return;
    }
    this.http
      .post(`/api/v1/approvals/tasks/${taskId}/decide`, {
        decision,
        reason: reason || null,
        forceOverride,
      })
      .subscribe({
        next: () => this.loadTasks(),
        error: (err) => this.errorMessage.set(extractApiErrorMessage(err, 'Decision failed')),
      });
  }
}
