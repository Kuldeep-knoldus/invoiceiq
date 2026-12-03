import { DatePipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { extractApiErrorMessage } from '../../core/api/api-error.util';
import { OrganizationUser } from '../../core/api/api.models';
import { Role } from '../../core/auth/auth.models';
import { EmptyStateComponent } from '../../shared/components/empty-state/empty-state.component';
import { FieldErrorComponent } from '../../shared/components/field-error/field-error.component';
import { StatusBadgeComponent } from '../../shared/components/status-badge/status-badge.component';

@Component({
  selector: 'app-users',
  standalone: true,
  imports: [
    DatePipe,
    ReactiveFormsModule,
    StatusBadgeComponent,
    EmptyStateComponent,
    FieldErrorComponent,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="flex flex-col gap-4">
      <header class="flex justify-between items-center gap-3 flex-wrap">
        <div>
          <h1 class="m-0 font-display text-[26px] font-semibold">Users &amp; Roles</h1>
          <p class="m-0 mt-1 text-xs text-on-surface-variant">
            Add team members and assign USER, MANAGER, or ADMIN roles for your organization.
          </p>
        </div>
        <div class="flex items-center gap-2">
          <button type="button" class="iq-btn iq-btn-secondary" (click)="loadUsers()">
            <span class="material-symbols-outlined text-[18px]" aria-hidden="true">refresh</span>
            <span>Refresh</span>
          </button>
          <button type="button" class="iq-btn iq-btn-primary" (click)="showForm.set(!showForm())">
            {{ showForm() ? 'Close Form' : 'Add User' }}
          </button>
        </div>
      </header>

      @if (errorMessage()) {
        <div class="iq-alert-error" role="alert">{{ errorMessage() }}</div>
      }
      @if (feedbackMessage()) {
        <div
          class="px-3.5 py-2.5 rounded-lg bg-success-container text-on-success-container text-[13px]">
          {{ feedbackMessage() }}
        </div>
      }

      @if (showForm()) {
        <section class="iq-card">
          <h2 class="m-0 mb-3 font-display text-base font-semibold">Add Organization User</h2>
          <form
            [formGroup]="userForm"
            (ngSubmit)="createUser()"
            class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3">
            <div>
              <label class="iq-label" for="u-name"
                >Display Name <span class="text-error" aria-hidden="true">*</span></label
              >
              <input
                id="u-name"
                type="text"
                class="iq-input"
                formControlName="displayName"
                maxlength="255"
                placeholder="Priya Nair" />
              <app-field-error [control]="userForm.controls.displayName" label="Display name" />
            </div>
            <div>
              <label class="iq-label" for="u-email"
                >Email <span class="text-error" aria-hidden="true">*</span></label
              >
              <input
                id="u-email"
                type="email"
                class="iq-input"
                formControlName="email"
                maxlength="320"
                placeholder="priya@company.com" />
              <app-field-error [control]="userForm.controls.email" label="Email" />
            </div>
            <div>
              <label class="iq-label" for="u-pass"
                >Password <span class="text-error" aria-hidden="true">*</span></label
              >
              <input
                id="u-pass"
                type="password"
                class="iq-input"
                formControlName="password"
                minlength="6"
                maxlength="128"
                placeholder="Min 6 characters" />
              <app-field-error [control]="userForm.controls.password" label="Password" />
            </div>
            <div>
              <label class="iq-label" for="u-role"
                >Role <span class="text-error" aria-hidden="true">*</span></label
              >
              <select id="u-role" class="iq-select" formControlName="role">
                @for (r of roles; track r) {
                  <option [value]="r">{{ r }}</option>
                }
              </select>
              <app-field-error [control]="userForm.controls.role" label="Role" />
            </div>
            <div class="col-span-full">
              <button type="submit" class="iq-btn iq-btn-primary" [disabled]="saving()">
                {{ saving() ? 'Saving...' : 'Create User' }}
              </button>
            </div>
          </form>
        </section>
      }

      @if (loading()) {
        <div class="iq-card">Loading organization users...</div>
      } @else if (users().length === 0) {
        <app-empty-state
          title="No users found"
          message="Add team members to collaborate on purchase orders, invoices, and approvals."
          icon="group" />
      } @else {
        <div class="iq-table-wrap">
          <table class="iq-table">
            <thead>
              <tr>
                <th>Name</th>
                <th>Email</th>
                <th>Role</th>
                <th>Status</th>
                <th>Joined</th>
              </tr>
            </thead>
            <tbody>
              @for (u of users(); track u.userId) {
                <tr>
                  <td class="font-medium">{{ u.displayName }}</td>
                  <td class="font-mono text-xs">{{ u.email }}</td>
                  <td class="min-w-[150px]">
                    <label class="sr-only" [for]="'role-' + u.userId"
                      >Role for {{ u.displayName }}</label
                    >
                    <select
                      [id]="'role-' + u.userId"
                      class="iq-select py-1 text-xs font-mono"
                      [disabled]="updatingUserId() === u.userId"
                      (change)="onRoleChange(u.userId, $event)">
                      @for (r of roles; track r) {
                        <option [value]="r" [selected]="r === u.role">{{ r }}</option>
                      }
                    </select>
                  </td>
                  <td><app-status-badge [status]="u.status" /></td>
                  <td class="text-xs text-on-surface-variant">
                    {{ u.joinedAt | date: 'mediumDate' }}
                  </td>
                </tr>
              }
            </tbody>
          </table>
        </div>
      }
    </div>
  `,
})
export class UsersComponent implements OnInit {
  private readonly http = inject(HttpClient);
  private readonly fb = inject(NonNullableFormBuilder);

  readonly roles: Role[] = ['USER', 'MANAGER', 'ADMIN'];
  readonly users = signal<OrganizationUser[]>([]);
  readonly loading = signal(true);
  readonly showForm = signal(false);
  readonly saving = signal(false);
  readonly updatingUserId = signal<string | null>(null);
  readonly errorMessage = signal<string | null>(null);
  readonly feedbackMessage = signal<string | null>(null);

  readonly userForm = this.fb.group({
    displayName: ['', [Validators.required, Validators.maxLength(255)]],
    email: ['', [Validators.required, Validators.email, Validators.maxLength(320)]],
    password: ['', [Validators.required, Validators.minLength(6), Validators.maxLength(128)]],
    role: ['USER' as Role, [Validators.required]],
  });

  ngOnInit(): void {
    this.loadUsers();
  }

  loadUsers(): void {
    this.loading.set(true);
    this.errorMessage.set(null);
    this.http.get<OrganizationUser[]>('/api/v1/users').subscribe({
      next: (list) => {
        this.users.set(list);
        this.loading.set(false);
      },
      error: (err) => {
        this.loading.set(false);
        this.errorMessage.set(extractApiErrorMessage(err, 'Failed to load users'));
      },
    });
  }

  createUser(): void {
    if (this.userForm.invalid) {
      this.userForm.markAllAsTouched();
      return;
    }
    this.saving.set(true);
    this.errorMessage.set(null);
    this.feedbackMessage.set(null);

    this.http.post<OrganizationUser>('/api/v1/users', this.userForm.getRawValue()).subscribe({
      next: (created) => {
        this.saving.set(false);
        this.showForm.set(false);
        this.userForm.reset({ displayName: '', email: '', password: '', role: 'USER' });
        this.feedbackMessage.set(`Added ${created.email} as ${created.role}.`);
        this.loadUsers();
      },
      error: (err) => {
        this.saving.set(false);
        this.errorMessage.set(extractApiErrorMessage(err, 'Failed to create user'));
      },
    });
  }

  onRoleChange(userId: string, event: Event): void {
    const select = event.target as HTMLSelectElement;
    const newRole = select.value as Role;
    const previous = this.users().find((u) => u.userId === userId)?.role;

    this.updatingUserId.set(userId);
    this.errorMessage.set(null);
    this.feedbackMessage.set(null);

    this.http.patch<OrganizationUser>(`/api/v1/users/${userId}/role`, { role: newRole }).subscribe({
      next: (updated) => {
        this.updatingUserId.set(null);
        this.users.update((list) => list.map((u) => (u.userId === userId ? updated : u)));
        this.feedbackMessage.set(`Updated ${updated.email} role to ${updated.role}.`);
      },
      error: (err) => {
        this.updatingUserId.set(null);
        if (previous) {
          select.value = previous;
        }
        this.errorMessage.set(extractApiErrorMessage(err, 'Failed to update role'));
      },
    });
  }
}
