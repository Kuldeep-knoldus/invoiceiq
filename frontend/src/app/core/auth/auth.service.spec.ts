import { DOCUMENT } from '@angular/common';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { vi } from 'vitest';
import { AuthResponse } from './auth.models';
import { AuthService } from './auth.service';

const MOCK_SESSION: AuthResponse = {
  accessToken: 'jwt-token-1',
  tokenType: 'Bearer',
  expiresAt: '2026-12-07T08:15:00Z',
  userId: 'user-1',
  email: 'admin@acme.test',
  displayName: 'Acme Admin',
  organizationId: 'org-1',
  organizationName: 'Acme Corp',
  role: 'ADMIN',
};

describe('AuthService', () => {
  let service: AuthService;
  let httpMock: HttpTestingController;
  let router: Router;
  let doc: Document;

  beforeEach(() => {
    vi.useFakeTimers();
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    service = TestBed.inject(AuthService);
    httpMock = TestBed.inject(HttpTestingController);
    router = TestBed.inject(Router);
    doc = TestBed.inject(DOCUMENT);
  });

  afterEach(() => {
    service.clearSession();
    httpMock.verify();
    vi.useRealTimers();
  });

  it('coalesces concurrent refresh requests into a single HTTP call', () => {
    const results: Array<AuthResponse | null> = [];
    service.refresh().subscribe((r) => results.push(r));
    service.refresh().subscribe((r) => results.push(r));

    const req = httpMock.expectOne('/api/v1/auth/refresh');
    req.flush(MOCK_SESSION);

    expect(results).toHaveLength(2);
    expect(results[0]?.accessToken).toBe('jwt-token-1');
    expect(results[1]?.accessToken).toBe('jwt-token-1');
  });

  it('logs out automatically after 30 minutes of inactivity and resets on user activity', () => {
    const navigateSpy = vi.spyOn(router, 'navigate').mockResolvedValue(true);

    service.login({ email: 'admin@acme.test', password: 'secret' }).subscribe();
    httpMock.expectOne('/api/v1/auth/login').flush(MOCK_SESSION);
    expect(service.isAuthenticated()).toBe(true);

    // Advance 20 minutes, then simulate user activity — should NOT log out at 30m total
    vi.advanceTimersByTime(20 * 60 * 1000);
    doc.dispatchEvent(new Event('keydown'));
    vi.advanceTimersByTime(20 * 60 * 1000);
    httpMock.expectNone('/api/v1/auth/logout');
    expect(service.isAuthenticated()).toBe(true);

    // Advance the remaining 10+ minutes without activity — should log out
    vi.advanceTimersByTime(10 * 60 * 1000);
    httpMock.expectOne('/api/v1/auth/logout').flush(null);

    expect(service.isAuthenticated()).toBe(false);
    expect(navigateSpy).toHaveBeenCalledWith(['/login']);
  });
});
