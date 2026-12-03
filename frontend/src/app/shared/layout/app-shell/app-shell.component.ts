import { HttpClient } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { NotificationItem, PageResponse } from '../../../core/api/api.models';
import { AuthService } from '../../../core/auth/auth.service';
import { UploadInvoiceModalComponent } from '../../components/upload-invoice-modal/upload-invoice-modal.component';

@Component({
  selector: 'app-shell',
  standalone: true,
  imports: [RouterOutlet, RouterLink, RouterLinkActive, UploadInvoiceModalComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="min-h-screen flex bg-surface">
      @if (mobileNavOpen()) {
        <div class="fixed inset-0 z-40 bg-black/40 lg:hidden" (click)="mobileNavOpen.set(false)"></div>
      }

      <aside
        class="w-[240px] shrink-0 bg-surface-low border-r border-outline-variant/65 flex flex-col justify-between p-4 fixed inset-y-0 left-0 z-45 transition-transform duration-200 lg:static lg:translate-x-0"
        [class.-translate-x-full]="!mobileNavOpen()"
        [class.translate-x-0]="mobileNavOpen()"
      >
        <div class="flex flex-col gap-5">
          <div class="flex items-center gap-2.5 px-1.5 pt-1">
            <div class="w-8 h-8 rounded-lg bg-primary text-on-primary flex items-center justify-center text-[20px]">
              <span class="material-symbols-outlined" aria-hidden="true">receipt_long</span>
            </div>
            <span class="font-display text-[17px] font-semibold tracking-tight">InvoiceIQ</span>
          </div>

          <div class="flex flex-col gap-1 px-2.5 py-2 rounded-lg bg-surface-container border border-outline-variant/55">
            <label class="sr-only" for="org-switcher">Active Organization</label>
            <select
              id="org-switcher"
              class="border-0 bg-transparent text-[13px] font-semibold text-on-surface p-0 w-full cursor-pointer focus:outline-none"
              [value]="session()?.organizationId ?? ''"
              (change)="onOrgSwitch($event)"
            >
              @if (profile()?.memberships?.length) {
                @for (m of profile()!.memberships; track m.organizationId) {
                  <option [value]="m.organizationId">{{ m.organizationName }}</option>
                }
              } @else {
                <option [value]="session()?.organizationId ?? ''">{{ session()?.organizationName }}</option>
              }
            </select>
            <span class="font-mono text-[11px] text-on-surface-variant">{{ session()?.role }}</span>
          </div>

          <nav aria-label="Primary navigation" class="flex flex-col gap-1" (click)="mobileNavOpen.set(false)">
            <a
              routerLink="/dashboard"
              routerLinkActive="bg-primary text-on-primary hover:bg-primary hover:text-on-primary"
              class="flex items-center gap-2.5 px-3 py-2 rounded-lg text-on-surface-variant hover:bg-surface-container hover:text-on-surface text-[13px] font-medium no-underline transition-colors"
            >
              <span class="material-symbols-outlined text-[18px]" aria-hidden="true">dashboard</span>
              <span>Dashboard &amp; Invoices</span>
            </a>
            <a
              routerLink="/purchase-orders"
              routerLinkActive="bg-primary text-on-primary hover:bg-primary hover:text-on-primary"
              class="flex items-center gap-2.5 px-3 py-2 rounded-lg text-on-surface-variant hover:bg-surface-container hover:text-on-surface text-[13px] font-medium no-underline transition-colors"
            >
              <span class="material-symbols-outlined text-[18px]" aria-hidden="true">shopping_cart</span>
              <span>Purchase Orders</span>
            </a>
            <a
              routerLink="/vendors"
              routerLinkActive="bg-primary text-on-primary hover:bg-primary hover:text-on-primary"
              class="flex items-center gap-2.5 px-3 py-2 rounded-lg text-on-surface-variant hover:bg-surface-container hover:text-on-surface text-[13px] font-medium no-underline transition-colors"
            >
              <span class="material-symbols-outlined text-[18px]" aria-hidden="true">storefront</span>
              <span>Vendors</span>
            </a>
            @if (canViewApprovals()) {
              <a
                routerLink="/approvals"
                routerLinkActive="bg-primary text-on-primary hover:bg-primary hover:text-on-primary"
                class="flex items-center gap-2.5 px-3 py-2 rounded-lg text-on-surface-variant hover:bg-surface-container hover:text-on-surface text-[13px] font-medium no-underline transition-colors"
              >
                <span class="material-symbols-outlined text-[18px]" aria-hidden="true">approval</span>
                <span>Approvals</span>
              </a>
            }
            <a
              routerLink="/assistant"
              routerLinkActive="bg-primary text-on-primary hover:bg-primary hover:text-on-primary"
              class="flex items-center gap-2.5 px-3 py-2 rounded-lg text-on-surface-variant hover:bg-surface-container hover:text-on-surface text-[13px] font-medium no-underline transition-colors"
            >
              <span class="material-symbols-outlined text-[18px]" aria-hidden="true">smart_toy</span>
              <span>Financial Q&amp;A</span>
            </a>
            <a
              routerLink="/notifications"
              routerLinkActive="bg-primary text-on-primary hover:bg-primary hover:text-on-primary"
              class="flex items-center gap-2.5 px-3 py-2 rounded-lg text-on-surface-variant hover:bg-surface-container hover:text-on-surface text-[13px] font-medium no-underline transition-colors"
            >
              <span class="material-symbols-outlined text-[18px]" aria-hidden="true">notifications</span>
              <span>Notifications</span>
            </a>
            <a
              routerLink="/settings"
              routerLinkActive="bg-primary text-on-primary hover:bg-primary hover:text-on-primary"
              class="flex items-center gap-2.5 px-3 py-2 rounded-lg text-on-surface-variant hover:bg-surface-container hover:text-on-surface text-[13px] font-medium no-underline transition-colors"
            >
              <span class="material-symbols-outlined text-[18px]" aria-hidden="true">settings</span>
              <span>Org &amp; Settings</span>
            </a>
            @if (canManageUsers()) {
              <a
                routerLink="/users"
                routerLinkActive="bg-primary text-on-primary hover:bg-primary hover:text-on-primary"
                class="flex items-center gap-2.5 px-3 py-2 rounded-lg text-on-surface-variant hover:bg-surface-container hover:text-on-surface text-[13px] font-medium no-underline transition-colors"
              >
                <span class="material-symbols-outlined text-[18px]" aria-hidden="true">group</span>
                <span>Users &amp; Roles</span>
              </a>
            }
          </nav>
        </div>

        <div class="pt-3.5 border-t border-outline-variant/65 flex items-center gap-2.5">
          <div class="w-8 h-8 rounded-full bg-primary-container text-on-primary-container flex items-center justify-center text-xs font-semibold shrink-0">
            {{ initials() }}
          </div>
          <div class="min-w-0 flex-1">
            <p class="m-0 text-xs font-semibold truncate">{{ session()?.displayName }}</p>
            <p class="m-0 font-mono text-[11px] text-on-surface-variant truncate">{{ session()?.email }}</p>
          </div>
          <button
            type="button"
            class="p-1 text-on-surface-variant hover:text-on-surface cursor-pointer"
            title="Sign out"
            aria-label="Sign out"
            (click)="auth.logout()"
          >
            <span class="material-symbols-outlined text-[18px]">logout</span>
          </button>
        </div>
      </aside>

      <div class="flex-1 min-w-0 flex flex-col">
        <header class="bg-surface-lowest border-b border-outline-variant/65 px-6 py-3 flex items-center justify-between gap-4">
          <div class="flex items-center gap-3">
            <button
              type="button"
              class="lg:hidden inline-flex p-1.5 border border-outline-variant rounded-lg cursor-pointer"
              aria-label="Toggle navigation"
              (click)="mobileNavOpen.set(!mobileNavOpen())"
            >
              <span class="material-symbols-outlined">menu</span>
            </button>
            <div class="flex items-center gap-2 text-xs text-on-surface-variant">
              <span class="font-mono">{{ session()?.organizationName }}</span>
              <span aria-hidden="true">·</span>
              <span>Role: {{ session()?.role }}</span>
            </div>
          </div>

          <div class="flex items-center gap-2.5">
            <div class="relative">
              <button
                type="button"
                class="iq-btn iq-btn-secondary"
                aria-label="Notifications"
                (click)="toggleNotifications()"
              >
                <span class="material-symbols-outlined" aria-hidden="true">notifications</span>
                @if (unreadCount() > 0) {
                  <span class="inline-flex items-center justify-center min-w-[18px] h-[18px] px-1.5 rounded-full bg-secondary text-on-secondary text-[11px] font-semibold">
                    {{ unreadCount() }}
                  </span>
                }
              </button>

              @if (notificationsOpen()) {
                <div class="absolute right-0 top-[calc(100%+8px)] w-80 max-h-96 overflow-y-auto z-40 bg-surface-lowest border border-outline-variant rounded-xl p-3 flex flex-col gap-2">
                  <div class="flex justify-between items-center">
                    <strong class="text-[13px]">Notifications</strong>
                    <div class="flex items-center gap-2">
                      <a
                        routerLink="/notifications"
                        class="text-primary text-xs no-underline hover:underline"
                        (click)="notificationsOpen.set(false)"
                      >
                        View all
                      </a>
                      <button type="button" class="text-on-surface-variant text-xs cursor-pointer" (click)="notificationsOpen.set(false)">
                        Close
                      </button>
                    </div>
                  </div>
                  @if (notifications().length === 0) {
                    <p class="my-2 text-xs text-on-surface-variant">No notifications yet.</p>
                  } @else {
                    @for (n of notifications(); track n.id) {
                      <div
                        class="p-2 rounded-lg bg-surface-low"
                        [class.border-l-3]="!n.readAt"
                        [class.border-primary]="!n.readAt"
                      >
                        <div class="font-semibold text-xs">{{ n.title }}</div>
                        <div class="text-xs text-on-surface-variant">{{ n.body }}</div>
                        @if (!n.readAt) {
                          <button type="button" class="text-primary text-xs mt-1 cursor-pointer" (click)="markRead(n.id)">
                            Mark read
                          </button>
                        }
                      </div>
                    }
                  }
                </div>
              }
            </div>

            @if (canUpload()) {
              <button type="button" class="iq-btn iq-btn-primary" (click)="uploadModalOpen.set(true)">
                <span class="material-symbols-outlined" aria-hidden="true">upload_file</span>
                <span>Upload Invoice</span>
              </button>
            }
          </div>
        </header>

        <main class="flex-1 p-4 lg:p-6 max-w-[1440px] w-full mx-auto">
          <router-outlet />
        </main>
      </div>
    </div>

    @if (uploadModalOpen()) {
      <app-upload-invoice-modal
        (closed)="uploadModalOpen.set(false)"
        (uploaded)="onInvoiceUploaded()"
      />
    }
  `,
})
export class AppShellComponent implements OnInit {
  readonly auth = inject(AuthService);
  private readonly http = inject(HttpClient);

  readonly session = this.auth.session;
  readonly profile = this.auth.profile;
  readonly mobileNavOpen = signal(false);
  readonly uploadModalOpen = signal(false);
  readonly notificationsOpen = signal(false);
  readonly notifications = signal<NotificationItem[]>([]);

  readonly unreadCount = computed(
    () => this.notifications().filter((n) => !n.readAt).length
  );

  readonly canUpload = computed(() =>
    this.auth.hasAnyRole('ADMIN', 'USER')
  );

  readonly canViewApprovals = computed(() =>
    this.auth.hasAnyRole('ADMIN', 'MANAGER')
  );

  readonly canManageUsers = computed(() =>
    this.auth.hasAnyRole('ADMIN')
  );

  readonly initials = computed(() => {
    const name = this.session()?.displayName ?? 'U';
    return name
      .split(/\s+/)
      .slice(0, 2)
      .map((p) => p[0]?.toUpperCase() ?? '')
      .join('');
  });

  ngOnInit(): void {
    if (!this.profile()) {
      this.auth.loadProfile().subscribe();
    }
    this.loadNotifications();
  }

  onOrgSwitch(event: Event): void {
    const orgId = (event.target as HTMLSelectElement).value;
    if (orgId && orgId !== this.session()?.organizationId) {
      this.auth.switchOrganization(orgId).subscribe();
    }
  }

  toggleNotifications(): void {
    const next = !this.notificationsOpen();
    this.notificationsOpen.set(next);
    if (next) {
      this.loadNotifications();
    }
  }

  loadNotifications(): void {
    this.http.get<PageResponse<NotificationItem>>('/api/v1/notifications').subscribe({
      next: (page) => this.notifications.set(page.content),
      error: () => {
        /* Ignore transient notification fetch failure */
      },
    });
  }

  markRead(id: string): void {
    this.http.post<NotificationItem>(`/api/v1/notifications/${id}/read`, null).subscribe({
      next: (updated) => {
        this.notifications.update((list) => list.map((n) => (n.id === id ? updated : n)));
      },
    });
  }

  onInvoiceUploaded(): void {
    this.uploadModalOpen.set(false);
    window.dispatchEvent(new CustomEvent('invoiceiq:refresh-invoices'));
  }
}
