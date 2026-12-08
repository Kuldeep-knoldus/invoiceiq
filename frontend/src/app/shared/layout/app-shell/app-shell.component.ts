import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  OnDestroy,
  OnInit,
  computed,
  inject,
  signal,
  viewChild,
} from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AuthService } from '../../../core/auth/auth.service';
import { NotificationService } from '../../../core/notifications/notification.service';
import { UploadInvoiceModalComponent } from '../../components/upload-invoice-modal/upload-invoice-modal.component';

@Component({
  selector: 'app-shell',
  standalone: true,
  imports: [RouterOutlet, RouterLink, RouterLinkActive, UploadInvoiceModalComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: {
    '(document:click)': 'onDocumentClick($event)',
    '(document:keydown.escape)': 'closePopovers()',
  },
  template: `
    <div class="min-h-screen flex bg-surface">
      @if (mobileNavOpen()) {
        <div class="fixed inset-0 z-40 bg-black/40 lg:hidden" (click)="mobileNavOpen.set(false)"></div>
      }

      <aside
        class="w-[244px] shrink-0 bg-[#0b1117] text-slate-100 border-r border-slate-800/80 flex flex-col justify-between fixed inset-y-0 left-0 z-45 transition-all duration-200 lg:sticky lg:top-0 lg:h-screen lg:overflow-y-auto lg:translate-x-0"
        [class.p-4]="!sidebarCollapsed()"
        [class.p-2.5]="sidebarCollapsed()"
        [class.lg:w-[244px]]="!sidebarCollapsed()"
        [class.lg:w-[72px]]="sidebarCollapsed()"
        [class.-translate-x-full]="!mobileNavOpen()"
        [class.translate-x-0]="mobileNavOpen()">
        <div class="flex flex-col gap-5">
          <div
            class="flex items-center gap-2.5 pt-1"
            [class.px-1.5]="!sidebarCollapsed()"
            [class.justify-center]="sidebarCollapsed()">
            <div
              class="w-8 h-8 rounded-lg bg-emerald-500 text-slate-950 flex items-center justify-center text-[20px] shadow-sm shrink-0">
              <span class="material-symbols-outlined" aria-hidden="true">receipt_long</span>
            </div>
            @if (!sidebarCollapsed()) {
              <span class="font-display text-[17px] font-semibold tracking-tight text-white">InvoiceIQ</span>
            }
          </div>

          @if (!sidebarCollapsed()) {
            <div class="flex flex-col gap-1 px-2.5 py-2 rounded-lg bg-white/5 border border-white/10">
              <label class="sr-only" for="org-switcher">Active Organization</label>
              <select
                id="org-switcher"
                class="border-0 bg-transparent text-[13px] font-semibold text-white p-0 w-full cursor-pointer focus:outline-none [&>option]:text-slate-900"
                (change)="onOrgSwitch($event)">
                @if (profile()?.memberships?.length) {
                  @for (m of profile()!.memberships; track m.organizationId) {
                    <option
                      [value]="m.organizationId"
                      [selected]="m.organizationId === (session()?.organizationId ?? '')">
                      {{ m.organizationName }}
                    </option>
                  }
                } @else {
                  <option [value]="session()?.organizationId ?? ''" selected>
                    {{ session()?.organizationName }}
                  </option>
                }
              </select>
              <span class="font-mono text-[11px] text-emerald-400">{{ session()?.role }}</span>
            </div>
          }

          <nav aria-label="Primary navigation" class="flex flex-col gap-1" (click)="mobileNavOpen.set(false)">
            <a
              routerLink="/dashboard"
              routerLinkActive="iq-nav-link-active"
              class="iq-nav-link"
              [class.justify-center]="sidebarCollapsed()"
              [class.px-2]="sidebarCollapsed()"
              title="Dashboard & Invoices">
              <span class="material-symbols-outlined text-[18px] shrink-0" aria-hidden="true">dashboard</span>
              @if (!sidebarCollapsed()) {
                <span>Dashboard &amp; Invoices</span>
              }
            </a>
            <a
              routerLink="/purchase-orders"
              routerLinkActive="iq-nav-link-active"
              class="iq-nav-link"
              [class.justify-center]="sidebarCollapsed()"
              [class.px-2]="sidebarCollapsed()"
              title="Purchase Orders">
              <span class="material-symbols-outlined text-[18px] shrink-0" aria-hidden="true">shopping_cart</span>
              @if (!sidebarCollapsed()) {
                <span>Purchase Orders</span>
              }
            </a>
            <a
              routerLink="/vendors"
              routerLinkActive="iq-nav-link-active"
              class="iq-nav-link"
              [class.justify-center]="sidebarCollapsed()"
              [class.px-2]="sidebarCollapsed()"
              title="Vendors">
              <span class="material-symbols-outlined text-[18px] shrink-0" aria-hidden="true">storefront</span>
              @if (!sidebarCollapsed()) {
                <span>Vendors</span>
              }
            </a>
            @if (canViewApprovals()) {
              <a
                routerLink="/approvals"
                routerLinkActive="iq-nav-link-active"
                class="iq-nav-link"
                [class.justify-center]="sidebarCollapsed()"
                [class.px-2]="sidebarCollapsed()"
                title="Approvals">
                <span class="material-symbols-outlined text-[18px] shrink-0" aria-hidden="true">approval</span>
                @if (!sidebarCollapsed()) {
                  <span>Approvals</span>
                }
              </a>
            }
            <a
              routerLink="/assistant"
              routerLinkActive="iq-nav-link-active"
              class="iq-nav-link"
              [class.justify-center]="sidebarCollapsed()"
              [class.px-2]="sidebarCollapsed()"
              title="IQ AI Agent">
              <span class="material-symbols-outlined text-[18px] shrink-0" aria-hidden="true">smart_toy</span>
              @if (!sidebarCollapsed()) {
                <span class="flex-1">IQ AI Agent</span>
                <span
                  class="px-1.5 py-0.5 rounded text-[9px] font-mono font-semibold uppercase tracking-wider bg-emerald-500/20 text-emerald-300 border border-emerald-400/30">
                  Voice
                </span>
              }
            </a>
            <a
              routerLink="/notifications"
              routerLinkActive="iq-nav-link-active"
              class="iq-nav-link"
              [class.justify-center]="sidebarCollapsed()"
              [class.px-2]="sidebarCollapsed()"
              title="Notifications">
              <span class="material-symbols-outlined text-[18px] shrink-0" aria-hidden="true">notifications</span>
              @if (!sidebarCollapsed()) {
                <span>Notifications</span>
              }
            </a>
            <a
              routerLink="/organizations"
              routerLinkActive="iq-nav-link-active"
              class="iq-nav-link"
              [class.justify-center]="sidebarCollapsed()"
              [class.px-2]="sidebarCollapsed()"
              title="Organizations">
              <span class="material-symbols-outlined text-[18px] shrink-0" aria-hidden="true">corporate_fare</span>
              @if (!sidebarCollapsed()) {
                <span>Organizations</span>
              }
            </a>
            @if (canManageUsers()) {
              <a
                routerLink="/users"
                routerLinkActive="iq-nav-link-active"
                class="iq-nav-link"
                [class.justify-center]="sidebarCollapsed()"
                [class.px-2]="sidebarCollapsed()"
                title="Users & Roles">
                <span class="material-symbols-outlined text-[18px] shrink-0" aria-hidden="true">group</span>
                @if (!sidebarCollapsed()) {
                  <span>Users &amp; Roles</span>
                }
              </a>
            }
            <a
              routerLink="/platform"
              routerLinkActive="iq-nav-link-active"
              class="iq-nav-link"
              [class.justify-center]="sidebarCollapsed()"
              [class.px-2]="sidebarCollapsed()"
              title="Platform & Roadmap">
              <span class="material-symbols-outlined text-[18px] shrink-0" aria-hidden="true">hub</span>
              @if (!sidebarCollapsed()) {
                <span>Platform &amp; Roadmap</span>
              }
            </a>
          </nav>
        </div>

        <div class="hidden lg:block pt-3 border-t border-white/10">
          <button
            type="button"
            class="w-full flex items-center gap-2 px-2.5 py-2 rounded-lg text-xs font-medium text-slate-300 hover:text-white hover:bg-white/10 cursor-pointer border-0 bg-transparent transition-colors"
            [class.justify-center]="sidebarCollapsed()"
            aria-label="Toggle sidebar"
            [attr.aria-expanded]="!sidebarCollapsed()"
            [title]="sidebarCollapsed() ? 'Expand sidebar' : 'Collapse sidebar'"
            (click)="toggleSidebar()">
            <span class="material-symbols-outlined text-[18px] shrink-0" aria-hidden="true">{{
              sidebarCollapsed() ? 'chevron_right' : 'chevron_left'
            }}</span>
            @if (!sidebarCollapsed()) {
              <span>Collapse</span>
            }
          </button>
        </div>
      </aside>

      <div class="flex-1 min-w-0 flex flex-col">
        <header
          class="sticky top-0 z-30 bg-surface-lowest/95 backdrop-blur-xs border-b border-outline-variant/65 px-6 py-3 flex items-center justify-between gap-4">
          <div class="flex items-center gap-3">
            <button
              type="button"
              class="lg:hidden inline-flex p-1.5 border border-outline-variant rounded-lg cursor-pointer"
              aria-label="Toggle navigation"
              (click)="mobileNavOpen.set(!mobileNavOpen())">
              <span class="material-symbols-outlined">menu</span>
            </button>
            <div class="flex items-center gap-2 text-xs text-on-surface-variant">
              <span class="font-mono">{{ session()?.organizationName }}</span>
              <span aria-hidden="true">·</span>
              <span>Role: {{ session()?.role }}</span>
            </div>
          </div>

          <div class="flex items-center gap-2.5">
            <div class="relative" #notificationContainer>
              <button
                type="button"
                class="iq-btn iq-btn-secondary"
                aria-label="Notifications"
                (click)="toggleNotifications()">
                <span class="material-symbols-outlined" aria-hidden="true">notifications</span>
                @if (unreadCount() > 0) {
                  <span
                    class="inline-flex items-center justify-center min-w-[18px] h-[18px] px-1.5 rounded-full bg-secondary text-on-secondary text-[11px] font-semibold">
                    {{ unreadCount() }}
                  </span>
                }
              </button>

              @if (notificationsOpen()) {
                <div
                  class="absolute right-0 top-[calc(100%+8px)] w-80 max-h-96 overflow-y-auto z-40 bg-surface-lowest border border-outline-variant rounded-xl p-3 flex flex-col gap-2">
                  <div class="flex justify-between items-center">
                    <strong class="text-[13px]">Notifications</strong>
                    <div class="flex items-center gap-2">
                      <a
                        routerLink="/notifications"
                        class="text-primary text-xs no-underline hover:underline"
                        (click)="notificationsOpen.set(false)">
                        View all
                      </a>
                      <button
                        type="button"
                        class="text-on-surface-variant text-xs cursor-pointer"
                        (click)="notificationsOpen.set(false)">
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
                        [class.border-primary]="!n.readAt">
                        <div class="font-semibold text-xs">{{ n.title }}</div>
                        <div class="text-xs text-on-surface-variant">{{ n.body }}</div>
                        @if (!n.readAt) {
                          <button
                            type="button"
                            class="text-primary text-xs mt-1 cursor-pointer"
                            (click)="markRead(n.id)">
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

            <div class="relative" #userMenuContainer>
              <button
                type="button"
                class="w-9 h-9 rounded-full bg-primary text-on-primary flex items-center justify-center text-xs font-semibold cursor-pointer border border-outline-variant/60 hover:opacity-90 transition-opacity"
                aria-label="User menu"
                [attr.aria-expanded]="userMenuOpen()"
                [title]="session()?.displayName ?? 'User menu'"
                (click)="toggleUserMenu()">
                {{ initials() }}
              </button>

              @if (userMenuOpen()) {
                <div
                  class="absolute right-0 top-[calc(100%+8px)] w-64 z-40 bg-surface-lowest border border-outline-variant rounded-xl shadow-lg p-3 flex flex-col gap-2.5">
                  <div class="pb-2 border-b border-outline-variant">
                    <div class="text-xs font-semibold text-on-surface truncate">
                      {{ session()?.displayName }}
                    </div>
                    <div class="font-mono text-[11px] text-on-surface-variant truncate">
                      {{ session()?.email }}
                    </div>
                    <div class="mt-1.5 flex items-center gap-1.5 flex-wrap">
                      <span class="font-mono text-[10px] px-1.5 py-0.5 rounded bg-surface-low text-on-surface">
                        {{ session()?.organizationName }}
                      </span>
                      <span
                        class="font-mono text-[10px] px-1.5 py-0.5 rounded bg-emerald-500/15 text-emerald-700 font-semibold">
                        {{ session()?.role }}
                      </span>
                    </div>
                  </div>

                  <button
                    type="button"
                    class="w-full flex items-center justify-between px-2.5 py-2 rounded-lg text-xs font-medium text-on-surface bg-transparent border-0 hover:bg-surface-low cursor-pointer"
                    (click)="toggleTheme()">
                    <span class="flex items-center gap-2">
                      <span class="material-symbols-outlined text-[17px]" aria-hidden="true">{{
                        darkMode() ? 'light_mode' : 'dark_mode'
                      }}</span>
                      <span>{{ darkMode() ? 'Light Theme' : 'Dark Theme' }}</span>
                    </span>
                    <span class="font-mono text-[10px] text-on-surface-variant">{{
                      darkMode() ? 'Dark' : 'Light'
                    }}</span>
                  </button>

                  <button
                    type="button"
                    class="w-full flex items-center gap-2 px-2.5 py-2 rounded-lg text-xs font-medium text-error bg-transparent border-0 hover:bg-error-container/60 cursor-pointer"
                    (click)="auth.logout()">
                    <span class="material-symbols-outlined text-[17px]" aria-hidden="true">logout</span>
                    <span>Sign Out</span>
                  </button>
                </div>
              }
            </div>
          </div>
        </header>

        <main class="flex-1 p-4 lg:p-6 max-w-[1440px] w-full mx-auto">
          <router-outlet />
        </main>
      </div>
    </div>

    @if (uploadModalOpen()) {
      <app-upload-invoice-modal (closed)="uploadModalOpen.set(false)" (uploaded)="onInvoiceUploaded()" />
    }
  `,
})
export class AppShellComponent implements OnInit, OnDestroy {
  readonly auth = inject(AuthService);
  private readonly notificationService = inject(NotificationService);
  private readonly notificationContainer = viewChild<ElementRef<HTMLElement>>('notificationContainer');
  private readonly userMenuContainer = viewChild<ElementRef<HTMLElement>>('userMenuContainer');
  private readonly refreshNotificationsListener = (): void => this.loadNotifications();

  readonly session = this.auth.session;
  readonly profile = this.auth.profile;
  readonly mobileNavOpen = signal(false);
  readonly sidebarCollapsed = signal(this.readStoredSidebarState());
  readonly uploadModalOpen = signal(false);
  readonly notificationsOpen = signal(false);
  readonly userMenuOpen = signal(false);
  readonly darkMode = signal(this.readStoredTheme());
  readonly notifications = this.notificationService.headerNotifications;

  readonly unreadCount = this.notificationService.unreadCount;

  readonly canUpload = computed(() => this.auth.hasAnyRole('ADMIN', 'USER'));

  readonly canViewApprovals = computed(() => this.auth.hasAnyRole('ADMIN', 'MANAGER'));

  readonly canManageUsers = computed(() => this.auth.hasAnyRole('ADMIN'));

  readonly initials = computed(() => {
    const name = this.session()?.displayName ?? 'U';
    return name
      .split(/\s+/)
      .slice(0, 2)
      .map((p) => p[0]?.toUpperCase() ?? '')
      .join('');
  });

  ngOnInit(): void {
    this.applyTheme(this.darkMode());
    if (!this.profile()) {
      this.auth.loadProfile().subscribe();
    }
    this.loadNotifications();
    window.addEventListener('invoiceiq:refresh-notifications', this.refreshNotificationsListener);
  }

  ngOnDestroy(): void {
    window.removeEventListener('invoiceiq:refresh-notifications', this.refreshNotificationsListener);
  }

  onOrgSwitch(event: Event): void {
    const orgId = (event.target as HTMLSelectElement).value;
    if (orgId && orgId !== this.session()?.organizationId) {
      this.auth.switchOrganization(orgId).subscribe({
        next: () => this.loadNotifications(),
      });
    }
  }

  toggleNotifications(): void {
    const next = !this.notificationsOpen();
    this.notificationsOpen.set(next);
    if (next) {
      this.userMenuOpen.set(false);
      this.loadNotifications();
    }
  }

  toggleUserMenu(): void {
    const next = !this.userMenuOpen();
    this.userMenuOpen.set(next);
    if (next) {
      this.notificationsOpen.set(false);
    }
  }

  toggleTheme(): void {
    const next = !this.darkMode();
    this.darkMode.set(next);
    this.applyTheme(next);
    try {
      localStorage.setItem('invoiceiq:theme', next ? 'dark' : 'light');
    } catch {
      /* Ignore storage quota/access errors */
    }
  }

  toggleSidebar(): void {
    const next = !this.sidebarCollapsed();
    this.sidebarCollapsed.set(next);
    try {
      localStorage.setItem('invoiceiq:sidebar-collapsed', String(next));
    } catch {
      /* Ignore storage quota/access errors */
    }
  }

  private readStoredSidebarState(): boolean {
    try {
      return localStorage.getItem('invoiceiq:sidebar-collapsed') === 'true';
    } catch {
      return false;
    }
  }

  closePopovers(): void {
    if (this.notificationsOpen()) {
      this.notificationsOpen.set(false);
    }
    if (this.userMenuOpen()) {
      this.userMenuOpen.set(false);
    }
  }

  onDocumentClick(event: MouseEvent): void {
    const target = event.target;
    if (!(target instanceof Node)) {
      return;
    }
    const notifEl = this.notificationContainer()?.nativeElement;
    if (this.notificationsOpen() && notifEl && !notifEl.contains(target)) {
      this.notificationsOpen.set(false);
    }
    const userEl = this.userMenuContainer()?.nativeElement;
    if (this.userMenuOpen() && userEl && !userEl.contains(target)) {
      this.userMenuOpen.set(false);
    }
  }

  private readStoredTheme(): boolean {
    try {
      return localStorage.getItem('invoiceiq:theme') === 'dark';
    } catch {
      return false;
    }
  }

  private applyTheme(dark: boolean): void {
    document.documentElement.classList.toggle('dark', dark);
  }

  loadNotifications(): void {
    this.notificationService.loadHeaderNotifications();
  }

  markRead(id: string): void {
    this.notificationService.markRead(id).subscribe();
  }

  onInvoiceUploaded(): void {
    this.uploadModalOpen.set(false);
    window.dispatchEvent(new CustomEvent('invoiceiq:refresh-invoices'));
  }
}
