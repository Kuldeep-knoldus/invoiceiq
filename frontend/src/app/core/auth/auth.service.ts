import { DOCUMENT } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { Injectable, OnDestroy, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Observable, catchError, finalize, map, of, shareReplay, tap } from 'rxjs';
import { AuthResponse, LoginRequest, RegisterRequest, UserProfileResponse } from './auth.models';

const IDLE_TIMEOUT_MS = 30 * 60 * 1000;
const ACTIVITY_EVENTS = ['pointerdown', 'keydown', 'scroll'] as const;

/**
 * Manages authentication state strictly in memory (access token) paired with
 * HttpOnly refresh cookie rotation via backend `/api/v1/auth/*` (ADR-003),
 * and logs out after 30 minutes of UI inactivity.
 */
@Injectable({ providedIn: 'root' })
export class AuthService implements OnDestroy {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly doc = inject(DOCUMENT);

  private readonly _session = signal<AuthResponse | null>(null);
  private readonly _profile = signal<UserProfileResponse | null>(null);

  private refreshInFlight$: Observable<AuthResponse | null> | null = null;
  private idleTimerId: ReturnType<typeof setTimeout> | null = null;
  private activityListening = false;
  private readonly onUserActivity = (): void => this.resetIdleTimer();

  readonly session = this._session.asReadonly();
  readonly profile = this._profile.asReadonly();
  readonly isAuthenticated = computed(() => this._session() !== null);
  readonly activeRole = computed(() => this._session()?.role ?? null);
  readonly activeOrganizationId = computed(() => this._session()?.organizationId ?? null);

  ngOnDestroy(): void {
    this.stopIdleTracking();
  }

  getAccessToken(): string | null {
    return this._session()?.accessToken ?? null;
  }

  hasAnyRole(...roles: string[]): boolean {
    const role = this._session()?.role;
    return role !== undefined && role !== null && roles.includes(role);
  }

  login(request: LoginRequest): Observable<AuthResponse> {
    return this.http
      .post<AuthResponse>('/api/v1/auth/login', request, { withCredentials: true })
      .pipe(tap((res) => this.setSession(res)));
  }

  register(request: RegisterRequest): Observable<AuthResponse> {
    return this.http
      .post<AuthResponse>('/api/v1/auth/register', request, { withCredentials: true })
      .pipe(tap((res) => this.setSession(res)));
  }

  refresh(organizationId?: string): Observable<AuthResponse | null> {
    if (!organizationId && this.refreshInFlight$) {
      return this.refreshInFlight$;
    }

    const params = organizationId ? { organizationId } : undefined;
    const request$ = this.http
      .post<AuthResponse>('/api/v1/auth/refresh', null, {
        params,
        withCredentials: true,
      })
      .pipe(
        tap((res) => this.setSession(res)),
        catchError(() => {
          this.clearSession();
          return of(null);
        }),
        finalize(() => {
          if (!organizationId) {
            this.refreshInFlight$ = null;
          }
        }),
        shareReplay(1),
      );

    if (!organizationId) {
      this.refreshInFlight$ = request$;
    }
    return request$;
  }

  switchOrganization(organizationId: string): Observable<AuthResponse> {
    return this.http.post<AuthResponse>('/api/v1/auth/switch-organization', { organizationId }).pipe(
      tap((res) => {
        this.setSession(res);
        this.loadProfile().subscribe();
      }),
    );
  }

  loadProfile(): Observable<UserProfileResponse> {
    return this.http.get<UserProfileResponse>('/api/v1/auth/me').pipe(tap((p) => this._profile.set(p)));
  }

  logout(): void {
    this.stopIdleTracking();
    this.http
      .post<void>('/api/v1/auth/logout', null, { withCredentials: true })
      .pipe(
        catchError(() => of(undefined)),
        map(() => undefined),
      )
      .subscribe(() => {
        this.clearSession();
        void this.router.navigate(['/login']);
      });
  }

  private setSession(res: AuthResponse): void {
    this._session.set(res);
    this.startIdleTracking();
  }

  clearSession(): void {
    this._session.set(null);
    this._profile.set(null);
    this.stopIdleTracking();
  }

  private startIdleTracking(): void {
    if (!this.activityListening) {
      ACTIVITY_EVENTS.forEach((event) => this.doc.addEventListener(event, this.onUserActivity, { passive: true }));
      this.activityListening = true;
    }
    this.resetIdleTimer();
  }

  private resetIdleTimer(): void {
    if (this.idleTimerId !== null) {
      clearTimeout(this.idleTimerId);
    }
    if (!this._session()) {
      this.idleTimerId = null;
      return;
    }
    this.idleTimerId = setTimeout(() => {
      if (this._session()) {
        this.logout();
      }
    }, IDLE_TIMEOUT_MS);
  }

  private stopIdleTracking(): void {
    if (this.idleTimerId !== null) {
      clearTimeout(this.idleTimerId);
      this.idleTimerId = null;
    }
    if (this.activityListening) {
      ACTIVITY_EVENTS.forEach((event) => this.doc.removeEventListener(event, this.onUserActivity));
      this.activityListening = false;
    }
  }
}
