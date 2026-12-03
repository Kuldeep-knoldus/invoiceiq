import { DatePipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import {
  ChangeDetectionStrategy,
  Component,
  OnInit,
  computed,
  inject,
  signal,
} from '@angular/core';
import { extractApiErrorMessage } from '../../core/api/api-error.util';
import { NotificationItem, PageResponse } from '../../core/api/api.models';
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
          [message]="
            unreadOnly()
              ? 'All notifications on this page have been read.'
              : 'You have no notifications yet.'
          "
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
                  <span class="text-xs text-on-surface-variant">{{
                    n.createdAt | date: 'medium'
                  }}</span>
                  @if (n.readAt) {
                    <span class="text-[11px] text-on-surface-variant">· Read</span>
                  }
                </div>
                <h2 class="m-0 mt-1.5 text-sm font-semibold text-on-surface">{{ n.title }}</h2>
                <p class="m-0 mt-1 text-[13px] text-on-surface-variant">{{ n.body }}</p>
              </div>
              @if (!n.readAt) {
                <button
                  type="button"
                  class="iq-btn iq-btn-secondary shrink-0"
                  (click)="markRead(n.id)">
                  Mark read
                </button>
              }
            </article>
          }
        </div>

        @if (totalPages() > 1) {
          <div class="flex items-center justify-between pt-2">
            <span class="text-xs text-on-surface-variant">
              Page {{ page() + 1 }} of {{ totalPages() }}
            </span>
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
  private readonly http = inject(HttpClient);

  readonly items = signal<NotificationItem[]>([]);
  readonly loading = signal(false);
  readonly errorMessage = signal<string | null>(null);
  readonly unreadOnly = signal(false);
  readonly page = signal(0);
  readonly totalPages = signal(0);
  readonly totalElements = signal(0);

  readonly unreadCountOnPage = computed(() => this.items().filter((n) => !n.readAt).length);
  readonly visibleItems = computed(() =>
    this.unreadOnly() ? this.items().filter((n) => !n.readAt) : this.items(),
  );

  ngOnInit(): void {
    this.loadPage(0);
  }

  loadPage(pageIndex: number): void {
    this.loading.set(true);
    this.errorMessage.set(null);
    this.http
      .get<PageResponse<NotificationItem>>('/api/v1/notifications', {
        params: { page: String(pageIndex), size: '20' },
      })
      .subscribe({
        next: (res) => {
          this.items.set(res.content);
          this.page.set(res.number);
          this.totalPages.set(res.totalPages);
          this.totalElements.set(res.totalElements);
          this.loading.set(false);
        },
        error: (err) => {
          this.errorMessage.set(extractApiErrorMessage(err, 'Failed to load notifications'));
          this.loading.set(false);
        },
      });
  }

  markRead(id: string): void {
    this.http.post<NotificationItem>(`/api/v1/notifications/${id}/read`, null).subscribe({
      next: (updated) => {
        this.items.update((list) => list.map((n) => (n.id === id ? updated : n)));
      },
      error: (err) =>
        this.errorMessage.set(extractApiErrorMessage(err, 'Failed to mark notification read')),
    });
  }
}
