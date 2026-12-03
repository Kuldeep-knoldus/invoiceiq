import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { OrganizationUser } from '../../core/api/api.models';
import { UsersComponent } from './users.component';

describe('UsersComponent', () => {
  let httpMock: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [UsersComponent],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();

    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('selects each user role rather than defaulting to the first option', async () => {
    const fixture = TestBed.createComponent(UsersComponent);
    fixture.detectChanges();

    const users: OrganizationUser[] = [
      {
        userId: 'u-1',
        email: 'user@example.com',
        displayName: 'User',
        role: 'USER',
        status: 'ACTIVE',
        joinedAt: '2026-12-03T00:00:00Z',
      },
      {
        userId: 'u-2',
        email: 'admin@example.com',
        displayName: 'Admin',
        role: 'ADMIN',
        status: 'ACTIVE',
        joinedAt: '2026-12-03T00:00:00Z',
      },
      {
        userId: 'u-3',
        email: 'manager@example.com',
        displayName: 'Manager',
        role: 'MANAGER',
        status: 'ACTIVE',
        joinedAt: '2026-12-03T00:00:00Z',
      },
    ];

    httpMock.expectOne('/api/v1/users').flush(users);
    await fixture.whenStable();
    fixture.detectChanges();

    const root = fixture.nativeElement as HTMLElement;
    expect((root.querySelector('#role-u-1') as HTMLSelectElement).value).toBe('USER');
    expect((root.querySelector('#role-u-2') as HTMLSelectElement).value).toBe('ADMIN');
    expect((root.querySelector('#role-u-3') as HTMLSelectElement).value).toBe('MANAGER');
  });

  it('reverts the role select when role update fails', async () => {
    const fixture = TestBed.createComponent(UsersComponent);
    fixture.detectChanges();

    httpMock.expectOne('/api/v1/users').flush([
      {
        userId: 'u-2',
        email: 'admin@example.com',
        displayName: 'Admin',
        role: 'ADMIN',
        status: 'ACTIVE',
        joinedAt: '2026-12-03T00:00:00Z',
      },
    ]);
    await fixture.whenStable();
    fixture.detectChanges();

    const select = (fixture.nativeElement as HTMLElement).querySelector(
      '#role-u-2',
    ) as HTMLSelectElement;
    expect(select.value).toBe('ADMIN');

    select.value = 'USER';
    select.dispatchEvent(new Event('change'));

    const patchReq = httpMock.expectOne('/api/v1/users/u-2/role');
    expect(patchReq.request.method).toBe('PATCH');
    patchReq.flush(
      { detail: 'Cannot demote the last active ADMIN' },
      { status: 409, statusText: 'Conflict' },
    );

    await fixture.whenStable();
    fixture.detectChanges();

    expect(select.value).toBe('ADMIN');
  });
});
