import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Observable, tap } from 'rxjs';
import { extractApiErrorMessage } from '../api/api-error.util';
import { NotificationItem, PageResponse } from '../api/api.models';

@Injectable({ providedIn: 'root' })
export class NotificationService {
  private readonly http = inject(HttpClient);

  readonly headerNotifications = signal<NotificationItem[]>([]);
  readonly pageItems = signal<NotificationItem[]>([]);
  readonly loading = signal(false);
  readonly errorMessage = signal<string | null>(null);
  readonly page = signal(0);
  readonly totalPages = signal(0);
  readonly totalElements = signal(0);

  readonly unreadCount = computed(() => this.headerNotifications().filter((n) => !n.readAt).length);

  loadHeaderNotifications(): void {
    this.http
      .get<PageResponse<NotificationItem>>('/api/v1/notifications', {
        params: { page: '0', size: '20' },
      })
      .subscribe({
        next: (res) => {
          this.headerNotifications.set(res.content);
          if (this.page() === 0) {
            this.pageItems.set(res.content);
            this.totalPages.set(res.totalPages);
            this.totalElements.set(res.totalElements);
          }
        },
        error: () => {
          /* Ignore transient header notification fetch failure */
        },
      });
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
          this.pageItems.set(res.content);
          this.page.set(res.number);
          this.totalPages.set(res.totalPages);
          this.totalElements.set(res.totalElements);
          if (res.number === 0) {
            this.headerNotifications.set(res.content);
          }
          this.loading.set(false);
        },
        error: (err) => {
          this.errorMessage.set(extractApiErrorMessage(err, 'Failed to load notifications'));
          this.loading.set(false);
        },
      });
  }

  markRead(id: string): Observable<NotificationItem> {
    return this.http.post<NotificationItem>(`/api/v1/notifications/${id}/read`, null).pipe(
      tap((updated) => {
        this.headerNotifications.update((list) => list.map((n) => (n.id === id ? updated : n)));
        this.pageItems.update((list) => list.map((n) => (n.id === id ? updated : n)));
      }),
    );
  }
}
