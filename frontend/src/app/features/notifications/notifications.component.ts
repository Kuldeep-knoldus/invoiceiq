import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';
import { extractApiErrorMessage } from '../../core/api/api-error.util';
import { NotificationService } from '../../core/notifications/notification.service';
import { EmptyStateComponent } from '../../shared/components/empty-state/empty-state.component';

@Component({
  selector: 'app-notifications',
  standalone: true,
  imports: [DatePipe, EmptyStateComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="flex flex-col gap-4">
      <header class="flex justify-between items-center gap-3 flex-wrap">
        <div>
          <h1 class="m-0 font-display text-[26px] font-semibold">Notifications</h1>
          <p class="m-0 mt-1 text-xs text-on-surface-variant">
            {{ totalElements() }} total · {{ unreadCountOnPage() }} unread on this page
          </p>
        </div>
        <div class="flex items-center gap-2">
          <button
            type="button"
            class="iq-btn"
            [class.iq-btn-primary]="!unreadOnly()"
            [class.iq-btn-secondary]="unreadOnly()"
            (click)="unreadOnly.set(false)">
            All
          </button>
          <button
            type="button"
            class="iq-btn"
            [class.iq-btn-primary]="unreadOnly()"
            [class.iq-btn-secondary]="!unreadOnly()"
            (click)="unreadOnly.set(true)">
            Unread Only
          </button>
          <button type="button" class="iq-btn iq-btn-secondary" (click)="loadPage(page())">
            <span class="material-symbols-outlined text-[18px]" aria-hidden="true">refresh</span>
            <span>Refresh</span>
          </button>
        </div>
      </header>

      @if (errorMessage()) {
        <app-empty-state
          title="Unable to load notifications"
          [message]="errorMessage()!"
          [isError]="true"
          [retryable]="true"
          (retry)="loadPage(page())" />
      } @else if (loading()) {
        <div class="iq-card">Loading notifications...</div>
      } @else if (visibleItems().length === 0) {
        <app-empty-state
          title="No notifications to show"
          [message]="unreadOnly() ? 'All notifications on this page have been read.' : 'You have no notifications yet.'"
          icon="notifications_none" />
      } @else {
        <div class="flex flex-col gap-2.5">
          @for (n of visibleItems(); track n.id) {
            <article
              class="iq-card flex items-start justify-between gap-4"
              [class.border-l-4]="!n.readAt"
              [class.border-l-primary]="!n.readAt">
              <div class="min-w-0 flex-1">
                <div class="flex items-center gap-2 flex-wrap">
                  <span
                    class="font-mono text-[11px] uppercase px-2 py-0.5 rounded bg-surface-container text-on-surface-variant">
                    {{ n.notificationType }}
                  </span>
                  <span class="text-xs text-on-surface-variant">{{ n.createdAt | date: 'medium' }}</span>
                  @if (n.readAt) {
                    <span class="text-[11px] text-on-surface-variant">· Read</span>
                  }
                </div>
                <h2 class="m-0 mt-1.5 text-sm font-semibold text-on-surface">{{ n.title }}</h2>
                <p class="m-0 mt-1 text-[13px] text-on-surface-variant">{{ n.body }}</p>
              </div>
              @if (!n.readAt) {
                <button type="button" class="iq-btn iq-btn-secondary shrink-0" (click)="markRead(n.id)">
                  Mark read
                </button>
              }
            </article>
          }
        </div>

        @if (totalPages() > 1) {
          <div class="flex items-center justify-between pt-2">
            <span class="text-xs text-on-surface-variant"> Page {{ page() + 1 }} of {{ totalPages() }} </span>
            <div class="flex gap-2">
              <button
                type="button"
                class="iq-btn iq-btn-secondary"
                [disabled]="page() <= 0"
                (click)="loadPage(page() - 1)">
                Previous
              </button>
              <button
                type="button"
                class="iq-btn iq-btn-secondary"
                [disabled]="page() + 1 >= totalPages()"
                (click)="loadPage(page() + 1)">
                Next
              </button>
            </div>
          </div>
        }
      }
    </div>
  `,
})
export class NotificationsComponent implements OnInit {
  private readonly notificationService = inject(NotificationService);

  readonly items = this.notificationService.pageItems;
  readonly loading = this.notificationService.loading;
  readonly errorMessage = this.notificationService.errorMessage;
  readonly unreadOnly = signal(false);
  readonly page = this.notificationService.page;
  readonly totalPages = this.notificationService.totalPages;
  readonly totalElements = this.notificationService.totalElements;

  readonly unreadCountOnPage = computed(() => this.items().filter((n) => !n.readAt).length);
  readonly visibleItems = computed(() => (this.unreadOnly() ? this.items().filter((n) => !n.readAt) : this.items()));

  ngOnInit(): void {
    this.loadPage(0);
  }

  loadPage(pageIndex: number): void {
    this.notificationService.loadPage(pageIndex);
  }

  markRead(id: string): void {
    this.notificationService.markRead(id).subscribe({
      error: (err) => this.errorMessage.set(extractApiErrorMessage(err, 'Failed to mark notification read')),
    });
  }
}
