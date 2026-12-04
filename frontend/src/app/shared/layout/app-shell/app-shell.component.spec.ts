import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { AuthService } from '../../../core/auth/auth.service';
import { AppShellComponent } from './app-shell.component';

describe('AppShellComponent', () => {
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [AppShellComponent],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        {
          provide: AuthService,
          useValue: {
            session: () => ({
              userId: 'u-1',
              email: 'user@example.com',
              displayName: 'Test User',
              organizationId: 'org-1',
              organizationName: 'Test Org',
              role: 'USER',
              accessToken: 'token',
            }),
            profile: () => ({
              userId: 'u-1',
              email: 'user@example.com',
              displayName: 'Test User',
              memberships: [],
            }),
            hasAnyRole: () => false,
            loadProfile: () => ({ subscribe: () => undefined }),
            switchOrganization: () => ({ subscribe: () => undefined }),
            logout: () => undefined,
          },
        },
      ],
    });
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('toggles notifications on bell click and closes when clicking outside', () => {
    const fixture = TestBed.createComponent(AppShellComponent);
    fixture.detectChanges();

    httpMock.expectOne('/api/v1/notifications?page=0&size=20').flush({
      content: [],
      number: 0,
      size: 20,
      totalElements: 0,
      totalPages: 0,
    });

    const bellButton = fixture.nativeElement.querySelector('button[aria-label="Notifications"]') as HTMLButtonElement;

    bellButton.click();
    fixture.detectChanges();
    httpMock.expectOne('/api/v1/notifications?page=0&size=20').flush({
      content: [],
      number: 0,
      size: 20,
      totalElements: 0,
      totalPages: 0,
    });
    expect(fixture.componentInstance.notificationsOpen()).toBe(true);

    // Clicking outside closes the popover
    document.body.click();
    fixture.detectChanges();
    expect(fixture.componentInstance.notificationsOpen()).toBe(false);

    // Re-open, then toggle closed via bell button
    bellButton.click();
    fixture.detectChanges();
    httpMock.expectOne('/api/v1/notifications?page=0&size=20').flush({
      content: [],
      number: 0,
      size: 20,
      totalElements: 0,
      totalPages: 0,
    });
    expect(fixture.componentInstance.notificationsOpen()).toBe(true);

    bellButton.click();
    fixture.detectChanges();
    expect(fixture.componentInstance.notificationsOpen()).toBe(false);
  });

  it('opens user menu with name, organization, and toggles dark theme', () => {
    const fixture = TestBed.createComponent(AppShellComponent);
    fixture.detectChanges();

    httpMock.expectOne('/api/v1/notifications?page=0&size=20').flush({
      content: [],
      number: 0,
      size: 20,
      totalElements: 0,
      totalPages: 0,
    });

    const userBtn = fixture.nativeElement.querySelector('button[aria-label="User menu"]') as HTMLButtonElement;
    userBtn.click();
    fixture.detectChanges();

    expect(fixture.componentInstance.userMenuOpen()).toBe(true);
    expect(fixture.nativeElement.textContent).toContain('Test User');
    expect(fixture.nativeElement.textContent).toContain('Test Org');

    fixture.componentInstance.toggleTheme();
    expect(document.documentElement.classList.contains('dark')).toBe(true);

    fixture.componentInstance.toggleTheme();
    expect(document.documentElement.classList.contains('dark')).toBe(false);

    document.body.click();
    fixture.detectChanges();
    expect(fixture.componentInstance.userMenuOpen()).toBe(false);

    const toggleSidebarBtn = fixture.nativeElement.querySelector(
      'button[aria-label="Toggle sidebar"]',
    ) as HTMLButtonElement;
    toggleSidebarBtn.click();
    fixture.detectChanges();
    expect(fixture.componentInstance.sidebarCollapsed()).toBe(true);

    toggleSidebarBtn.click();
    fixture.detectChanges();
    expect(fixture.componentInstance.sidebarCollapsed()).toBe(false);
  });
});
