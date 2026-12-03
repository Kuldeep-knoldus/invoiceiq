import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Observable, catchError, map, of, tap } from 'rxjs';
import {
  AuthResponse,
  LoginRequest,
  RegisterRequest,
  UserProfileResponse,
} from './auth.models';

/**
 * Manages authentication state strictly in memory (access token) paired with
 * HttpOnly refresh cookie rotation via backend `/api/v1/auth/*` (ADR-003).
 */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);

  private readonly _session = signal<AuthResponse | null>(null);
  private readonly _profile = signal<UserProfileResponse | null>(null);

  readonly session = this._session.asReadonly();
  readonly profile = this._profile.asReadonly();
  readonly isAuthenticated = computed(() => this._session() !== null);
  readonly activeRole = computed(() => this._session()?.role ?? null);
  readonly activeOrganizationId = computed(() => this._session()?.organizationId ?? null);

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
    const params = organizationId ? { organizationId } : undefined;
    return this.http
      .post<AuthResponse>('/api/v1/auth/refresh', null, {
        params,
        withCredentials: true,
      })
      .pipe(
        tap((res) => this.setSession(res)),
        catchError(() => {
          this.clearSession();
          return of(null);
        })
      );
  }

  switchOrganization(organizationId: string): Observable<AuthResponse> {
    return this.http
      .post<AuthResponse>('/api/v1/auth/switch-organization', { organizationId })
      .pipe(
        tap((res) => {
          this.setSession(res);
          this.loadProfile().subscribe();
        })
      );
  }

  loadProfile(): Observable<UserProfileResponse> {
    return this.http
      .get<UserProfileResponse>('/api/v1/auth/me')
      .pipe(tap((p) => this._profile.set(p)));
  }

  logout(): void {
    this.http
      .post<void>('/api/v1/auth/logout', null, { withCredentials: true })
      .pipe(
        catchError(() => of(undefined)),
        map(() => undefined)
      )
      .subscribe(() => {
        this.clearSession();
        void this.router.navigate(['/login']);
      });
  }

  private setSession(res: AuthResponse): void {
    this._session.set(res);
  }

  clearSession(): void {
    this._session.set(null);
    this._profile.set(null);
  }
}
