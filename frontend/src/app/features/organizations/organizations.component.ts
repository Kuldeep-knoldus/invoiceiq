import { HttpClient } from '@angular/common/http';
import {
  ChangeDetectionStrategy,
  Component,
  OnInit,
  computed,
  inject,
  signal,
} from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { extractApiErrorMessage } from '../../core/api/api-error.util';
import { ManagedOrganization } from '../../core/api/api.models';
import { AuthService } from '../../core/auth/auth.service';
import { EmptyStateComponent } from '../../shared/components/empty-state/empty-state.component';
import { FieldErrorComponent } from '../../shared/components/field-error/field-error.component';
import { StatusBadgeComponent } from '../../shared/components/status-badge/status-badge.component';

@Component({
  selector: 'app-organizations',
  standalone: true,
  imports: [ReactiveFormsModule, StatusBadgeComponent, EmptyStateComponent, FieldErrorComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="flex flex-col gap-4">
      <header class="flex justify-between items-center gap-3 flex-wrap">
        <div>
          <h1 class="m-0 font-display text-[26px] font-semibold">Organizations</h1>
          <p class="m-0 mt-1 text-xs text-on-surface-variant">
            Manage tenant organizations, regional defaults, and switch active workspace.
          </p>
        </div>
        <div class="flex items-center gap-2">
          <button type="button" class="iq-btn iq-btn-secondary" (click)="loadOrganizations()">
            <span class="material-symbols-outlined text-[18px]" aria-hidden="true">refresh</span>
            <span>Refresh</span>
          </button>
          @if (isAdmin()) {
            <button type="button" class="iq-btn iq-btn-primary" (click)="toggleCreateForm()">
              {{ showForm() ? 'Close Form' : 'Add Organization' }}
            </button>
          }
        </div>
      </header>

      @if (errorMessage()) {
        <div class="iq-alert-error" role="alert">{{ errorMessage() }}</div>
      }
      @if (feedbackMessage()) {
        <div
          class="px-3.5 py-2.5 rounded-lg bg-success-container text-on-success-container text-sm"
          role="status">
          {{ feedbackMessage() }}
        </div>
      }

      @if (isAdmin() && showForm()) {
        <section class="iq-card">
          <h2 class="m-0 mb-3 font-display text-base font-semibold">
            {{ editingOrgId() ? 'Update Organization' : 'Add Organization' }}
          </h2>
          <form
            [formGroup]="orgForm"
            (ngSubmit)="saveOrganization()"
            class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3">
            <div>
              <label class="iq-label" for="org-name">
                Name <span class="text-error" aria-hidden="true">*</span>
              </label>
              <input
                id="org-name"
                type="text"
                class="iq-input"
                formControlName="name"
                maxlength="255"
                placeholder="Acme India Pvt Ltd" />
              <app-field-error [control]="orgForm.controls.name" label="Name" />
            </div>
            <div>
              <label class="iq-label" for="org-slug">
                Slug <span class="text-error" aria-hidden="true">*</span>
              </label>
              <input
                id="org-slug"
                type="text"
                class="iq-input font-mono"
                formControlName="slug"
                maxlength="120"
                [readonly]="!!editingOrgId()"
                placeholder="acme-india" />
              <app-field-error [control]="orgForm.controls.slug" label="Slug" />
            </div>
            <div>
              <label class="iq-label" for="org-country">Default Country (ISO 2)</label>
              <input
                id="org-country"
                type="text"
                class="iq-input font-mono uppercase"
                formControlName="defaultCountryCode"
                maxlength="2"
                placeholder="IN" />
              <app-field-error [control]="orgForm.controls.defaultCountryCode" label="Country" />
            </div>
            <div>
              <label class="iq-label" for="org-currency">Default Currency (ISO 3)</label>
              <input
                id="org-currency"
                type="text"
                class="iq-input font-mono uppercase"
                formControlName="defaultCurrencyCode"
                maxlength="3"
                placeholder="INR" />
              <app-field-error [control]="orgForm.controls.defaultCurrencyCode" label="Currency" />
            </div>
            <div>
              <label class="iq-label" for="org-tz">Business Timezone</label>
              <input
                id="org-tz"
                type="text"
                class="iq-input font-mono"
                formControlName="businessTimezone"
                maxlength="64"
                placeholder="Asia/Kolkata" />
            </div>
            <div class="col-span-full flex gap-2">
              <button type="submit" class="iq-btn iq-btn-primary" [disabled]="saving()">
                {{
                  saving()
                    ? 'Saving...'
                    : editingOrgId()
                      ? 'Update Organization'
                      : 'Create Organization'
                }}
              </button>
              @if (editingOrgId()) {
                <button type="button" class="iq-btn iq-btn-secondary" (click)="cancelEdit()">
                  Cancel
                </button>
              }
            </div>
          </form>
        </section>
      }

      @if (loading()) {
        <div class="iq-card">Loading organizations...</div>
      } @else if (organizations().length === 0) {
        <app-empty-state
          title="No organizations found"
          message="Create an organization to manage invoices, purchase orders, and vendors."
          icon="corporate_fare" />
      } @else {
        <div class="iq-table-wrap">
          <table class="iq-table">
            <thead>
              <tr>
                <th>Name</th>
                <th>Slug</th>
                <th>Country</th>
                <th>Currency</th>
                <th>Timezone</th>
                <th>Role</th>
                <th>Status</th>
                <th>Actions</th>
              </tr>
            </thead>
            <tbody>
              @for (org of organizations(); track org.id) {
                <tr>
                  <td class="font-medium">
                    <span>{{ org.name }}</span>
                    @if (org.active) {
                      <span
                        class="ml-2 px-2 py-0.5 rounded bg-primary text-on-primary text-xs font-medium">
                        Active
                      </span>
                    }
                  </td>
                  <td class="font-mono text-xs">{{ org.slug }}</td>
                  <td class="font-mono text-xs">{{ org.defaultCountryCode }}</td>
                  <td class="font-mono text-xs">{{ org.defaultCurrencyCode }}</td>
                  <td class="font-mono text-xs">{{ org.businessTimezone }}</td>
                  <td class="font-mono text-xs">{{ org.role }}</td>
                  <td><app-status-badge [status]="org.status" /></td>
                  <td>
                    <div class="flex items-center gap-1.5">
                      @if (!org.active) {
                        <button
                          type="button"
                          class="iq-btn iq-btn-secondary py-1 px-2.5 text-xs"
                          (click)="switchTo(org.id)">
                          Switch
                        </button>
                      }
                      @if (org.role === 'ADMIN') {
                        <button
                          type="button"
                          class="iq-btn iq-btn-secondary py-1 px-2.5 text-xs"
                          (click)="startEdit(org)">
                          Edit
                        </button>
                        @if (!org.active) {
                          <button
                            type="button"
                            class="iq-btn iq-btn-danger py-1 px-2.5 text-xs"
                            (click)="deleteOrganization(org)">
                            Delete
                          </button>
                        }
                      }
                    </div>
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
export class OrganizationsComponent implements OnInit {
  private readonly http = inject(HttpClient);
  private readonly fb = inject(NonNullableFormBuilder);
  private readonly auth = inject(AuthService);

  readonly isAdmin = computed(() => this.auth.hasAnyRole('ADMIN'));
  readonly organizations = signal<ManagedOrganization[]>([]);
  readonly loading = signal(true);
  readonly showForm = signal(false);
  readonly saving = signal(false);
  readonly editingOrgId = signal<string | null>(null);
  readonly errorMessage = signal<string | null>(null);
  readonly feedbackMessage = signal<string | null>(null);

  readonly orgForm = this.fb.group({
    name: ['', [Validators.required, Validators.maxLength(255)]],
    slug: [
      '',
      [
        Validators.required,
        Validators.minLength(2),
        Validators.maxLength(120),
        Validators.pattern(/^[a-z0-9-]+$/),
      ],
    ],
    defaultCountryCode: ['IN', [Validators.minLength(2), Validators.maxLength(2)]],
    defaultCurrencyCode: ['INR', [Validators.minLength(3), Validators.maxLength(3)]],
    businessTimezone: ['Asia/Kolkata', [Validators.maxLength(64)]],
  });

  ngOnInit(): void {
    this.loadOrganizations();
  }

  loadOrganizations(): void {
    this.loading.set(true);
    this.errorMessage.set(null);
    this.http.get<ManagedOrganization[]>('/api/v1/organizations').subscribe({
      next: (list) => {
        this.organizations.set(list);
        this.loading.set(false);
      },
      error: (err) => {
        this.loading.set(false);
        this.errorMessage.set(extractApiErrorMessage(err, 'Failed to load organizations'));
      },
    });
  }

  toggleCreateForm(): void {
    if (this.showForm()) {
      this.cancelEdit();
    } else {
      this.editingOrgId.set(null);
      this.orgForm.reset({
        name: '',
        slug: '',
        defaultCountryCode: 'IN',
        defaultCurrencyCode: 'INR',
        businessTimezone: 'Asia/Kolkata',
      });
      this.showForm.set(true);
    }
  }

  startEdit(org: ManagedOrganization): void {
    this.editingOrgId.set(org.id);
    this.orgForm.setValue({
      name: org.name,
      slug: org.slug,
      defaultCountryCode: org.defaultCountryCode,
      defaultCurrencyCode: org.defaultCurrencyCode,
      businessTimezone: org.businessTimezone,
    });
    this.showForm.set(true);
    this.errorMessage.set(null);
    this.feedbackMessage.set(null);
  }

  cancelEdit(): void {
    this.editingOrgId.set(null);
    this.showForm.set(false);
  }

  saveOrganization(): void {
    if (this.orgForm.invalid) {
      this.orgForm.markAllAsTouched();
      return;
    }
    this.saving.set(true);
    this.errorMessage.set(null);
    this.feedbackMessage.set(null);

    const v = this.orgForm.getRawValue();
    const editId = this.editingOrgId();
    const req$ = editId
      ? this.http.put<ManagedOrganization>(`/api/v1/organizations/${editId}`, {
          name: v.name,
          defaultCountryCode: v.defaultCountryCode,
          defaultCurrencyCode: v.defaultCurrencyCode,
          businessTimezone: v.businessTimezone,
        })
      : this.http.post<ManagedOrganization>('/api/v1/organizations', v);

    req$.subscribe({
      next: (saved) => {
        this.saving.set(false);
        this.cancelEdit();
        this.feedbackMessage.set(
          editId
            ? `Updated organization "${saved.name}".`
            : `Created organization "${saved.name}".`,
        );
        this.auth.loadProfile().subscribe();
        this.loadOrganizations();
      },
      error: (err) => {
        this.saving.set(false);
        this.errorMessage.set(extractApiErrorMessage(err, 'Failed to save organization'));
      },
    });
  }

  switchTo(organizationId: string): void {
    this.errorMessage.set(null);
    this.auth.switchOrganization(organizationId).subscribe({
      next: () => {
        this.feedbackMessage.set('Switched active organization.');
        this.loadOrganizations();
      },
      error: (err) =>
        this.errorMessage.set(extractApiErrorMessage(err, 'Failed to switch organization')),
    });
  }

  deleteOrganization(org: ManagedOrganization): void {
    this.errorMessage.set(null);
    this.feedbackMessage.set(null);
    this.http.delete<void>(`/api/v1/organizations/${org.id}`).subscribe({
      next: () => {
        this.feedbackMessage.set(`Archived organization "${org.name}".`);
        this.auth.loadProfile().subscribe();
        this.loadOrganizations();
      },
      error: (err) =>
        this.errorMessage.set(extractApiErrorMessage(err, 'Failed to delete organization')),
    });
  }
}
