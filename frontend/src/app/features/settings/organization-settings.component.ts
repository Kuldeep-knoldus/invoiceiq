import { DatePipe, JsonPipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import {
  ChangeDetectionStrategy,
  Component,
  OnInit,
  computed,
  inject,
  signal,
} from '@angular/core';
import {
  AbstractControl,
  NonNullableFormBuilder,
  ReactiveFormsModule,
  ValidationErrors,
  Validators,
} from '@angular/forms';
import { extractApiErrorMessage } from '../../core/api/api-error.util';
import { OrganizationInfo, OrganizationSetting } from '../../core/api/api.models';
import { AuthService } from '../../core/auth/auth.service';
import { EmptyStateComponent } from '../../shared/components/empty-state/empty-state.component';
import { FieldErrorComponent } from '../../shared/components/field-error/field-error.component';
import { StatusBadgeComponent } from '../../shared/components/status-badge/status-badge.component';

function jsonObjectValidator(control: AbstractControl): ValidationErrors | null {
  const raw = String(control.value ?? '').trim();
  if (!raw) {
    return null;
  }
  try {
    const parsed = JSON.parse(raw);
    if (parsed === null || Array.isArray(parsed) || typeof parsed !== 'object') {
      return { pattern: true };
    }
    return null;
  } catch {
    return { pattern: true };
  }
}

@Component({
  selector: 'app-organization-settings',
  standalone: true,
  imports: [
    DatePipe,
    JsonPipe,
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
          <h1 class="m-0 font-display text-[26px] font-semibold">Organization &amp; Settings</h1>
          <p class="m-0 mt-1 text-xs text-on-surface-variant">
            Tenant profile, regional defaults, and configurable organization settings
          </p>
        </div>
        <button type="button" class="iq-btn iq-btn-secondary" (click)="loadAll()">
          <span class="material-symbols-outlined text-[18px]" aria-hidden="true">refresh</span>
          <span>Refresh</span>
        </button>
      </header>

      @if (errorMessage()) {
        <div class="iq-alert-error">{{ errorMessage() }}</div>
      }
      @if (feedbackMessage()) {
        <div
          class="px-3.5 py-2.5 rounded-lg bg-success-container text-on-success-container text-[13px]">
          {{ feedbackMessage() }}
        </div>
      }

      @if (org(); as o) {
        <section class="iq-card">
          <div class="flex items-center justify-between gap-3 flex-wrap mb-3">
            <h2 class="m-0 font-display text-base font-semibold">Organization Profile</h2>
            <app-status-badge [status]="o.status" />
          </div>
          <div class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-5 gap-4">
            <div>
              <div class="text-xs text-on-surface-variant">Name</div>
              <div class="font-semibold text-sm mt-0.5">{{ o.name }}</div>
            </div>
            <div>
              <div class="text-xs text-on-surface-variant">Slug</div>
              <div class="font-mono text-sm mt-0.5">{{ o.slug }}</div>
            </div>
            <div>
              <div class="text-xs text-on-surface-variant">Default Country</div>
              <div class="font-mono text-sm mt-0.5">{{ o.defaultCountryCode }}</div>
            </div>
            <div>
              <div class="text-xs text-on-surface-variant">Default Currency</div>
              <div class="font-mono text-sm mt-0.5">{{ o.defaultCurrencyCode }}</div>
            </div>
            <div>
              <div class="text-xs text-on-surface-variant">Business Timezone</div>
              <div class="font-mono text-sm mt-0.5">{{ o.businessTimezone }}</div>
            </div>
          </div>
        </section>
      }

      @if (isOrgAdmin()) {
        <section class="iq-card">
          <h2 class="m-0 mb-3 font-display text-base font-semibold">Upsert Organization Setting</h2>
          <form [formGroup]="settingForm" (ngSubmit)="saveSetting()" class="flex flex-col gap-3">
            <div class="grid grid-cols-1 md:grid-cols-2 gap-3">
              <div>
                <label class="iq-label" for="org-setting-key">
                  Setting Key <span class="text-error" aria-hidden="true">*</span>
                </label>
                <input
                  id="org-setting-key"
                  type="text"
                  class="iq-input font-mono"
                  formControlName="settingKey"
                  maxlength="128"
                  placeholder="approval.threshold" />
                <app-field-error [control]="settingForm.controls.settingKey" label="Setting key" />
              </div>
              <div>
                <label class="iq-label" for="org-setting-value">
                  JSON Value (Object) <span class="text-error" aria-hidden="true">*</span>
                </label>
                <textarea
                  id="org-setting-value"
                  rows="3"
                  class="iq-input font-mono"
                  formControlName="valueJson"
                  placeholder='{"amount": 50000}'></textarea>
                <app-field-error
                  [control]="settingForm.controls.valueJson"
                  label="Setting value"
                  patternHint='Must be a valid JSON object (e.g. {"enabled": true}).' />
              </div>
            </div>
            <div>
              <button type="submit" class="iq-btn iq-btn-primary" [disabled]="saving()">
                {{ saving() ? 'Saving...' : 'Save Setting' }}
              </button>
            </div>
          </form>
        </section>
      }

      @if (settings().length === 0) {
        <app-empty-state
          title="No organization settings configured"
          message="Custom tenant settings will appear here once created by an organization administrator."
          icon="tune" />
      } @else {
        <div class="iq-table-wrap">
          <table class="iq-table">
            <thead>
              <tr>
                <th>Setting Key</th>
                <th>Value</th>
                <th>Updated At</th>
                @if (isOrgAdmin()) {
                  <th>Action</th>
                }
              </tr>
            </thead>
            <tbody>
              @for (s of settings(); track s.id) {
                <tr>
                  <td class="font-mono font-medium">{{ s.settingKey }}</td>
                  <td class="font-mono text-xs">{{ s.settingValue | json }}</td>
                  <td class="text-xs text-on-surface-variant">
                    {{ s.updatedAt | date: 'medium' }}
                  </td>
                  @if (isOrgAdmin()) {
                    <td>
                      <button
                        type="button"
                        class="iq-btn iq-btn-secondary py-1 px-2.5 text-xs"
                        (click)="editSetting(s)">
                        Edit
                      </button>
                    </td>
                  }
                </tr>
              }
            </tbody>
          </table>
        </div>
      }
    </div>
  `,
})
export class OrganizationSettingsComponent implements OnInit {
  private readonly http = inject(HttpClient);
  private readonly fb = inject(NonNullableFormBuilder);
  private readonly auth = inject(AuthService);

  readonly org = signal<OrganizationInfo | null>(null);
  readonly settings = signal<OrganizationSetting[]>([]);
  readonly errorMessage = signal<string | null>(null);
  readonly feedbackMessage = signal<string | null>(null);
  readonly saving = signal(false);

  readonly isOrgAdmin = computed(() => this.auth.activeRole() === 'ADMIN');

  readonly settingForm = this.fb.group({
    settingKey: ['', [Validators.required, Validators.maxLength(128)]],
    valueJson: ['{}', [Validators.required, jsonObjectValidator]],
  });

  ngOnInit(): void {
    this.loadAll();
  }

  loadAll(): void {
    this.errorMessage.set(null);
    this.http.get<OrganizationInfo>('/api/v1/organizations/current').subscribe({
      next: (o) => this.org.set(o),
      error: (err) =>
        this.errorMessage.set(extractApiErrorMessage(err, 'Failed to load organization')),
    });
    this.http.get<OrganizationSetting[]>('/api/v1/organizations/current/settings').subscribe({
      next: (list) => this.settings.set(list),
      error: (err) => this.errorMessage.set(extractApiErrorMessage(err, 'Failed to load settings')),
    });
  }

  editSetting(setting: OrganizationSetting): void {
    this.settingForm.patchValue({
      settingKey: setting.settingKey,
      valueJson: JSON.stringify(setting.settingValue ?? {}, null, 2),
    });
    this.feedbackMessage.set(null);
  }

  saveSetting(): void {
    if (this.settingForm.invalid) {
      this.settingForm.markAllAsTouched();
      return;
    }

    const { settingKey, valueJson } = this.settingForm.getRawValue();
    const trimmedKey = settingKey.trim();
    const parsedValue = JSON.parse(valueJson) as Record<string, unknown>;

    this.saving.set(true);
    this.errorMessage.set(null);
    this.feedbackMessage.set(null);

    this.http
      .put<OrganizationSetting>(
        `/api/v1/organizations/current/settings/${encodeURIComponent(trimmedKey)}`,
        {
          value: parsedValue,
        },
      )
      .subscribe({
        next: (saved) => {
          this.saving.set(false);
          this.feedbackMessage.set(`Setting "${saved.settingKey}" saved.`);
          this.loadAll();
        },
        error: (err) => {
          this.saving.set(false);
          this.errorMessage.set(extractApiErrorMessage(err, 'Failed to save setting'));
        },
      });
  }
}
