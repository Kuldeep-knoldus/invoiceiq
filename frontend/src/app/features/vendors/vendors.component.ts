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
import { PageResponse, Vendor } from '../../core/api/api.models';
import { AuthService } from '../../core/auth/auth.service';
import { EmptyStateComponent } from '../../shared/components/empty-state/empty-state.component';
import { FieldErrorComponent } from '../../shared/components/field-error/field-error.component';
import { StatusBadgeComponent } from '../../shared/components/status-badge/status-badge.component';

@Component({
  selector: 'app-vendors',
  standalone: true,
  imports: [ReactiveFormsModule, StatusBadgeComponent, EmptyStateComponent, FieldErrorComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="flex flex-col gap-4">
      <header class="flex justify-between items-center gap-3 flex-wrap">
        <div>
          <h1 class="m-0 font-display text-[26px] font-semibold">Vendors</h1>
          <p class="m-0 mt-1 text-xs text-on-surface-variant">
            Manage supplier master records for invoices and purchase orders.
          </p>
        </div>
        @if (canCreate()) {
          <button type="button" class="iq-btn iq-btn-primary" (click)="showForm.set(!showForm())">
            {{ showForm() ? 'Close Form' : 'Add Vendor' }}
          </button>
        }
      </header>

      @if (errorMessage()) {
        <div class="iq-alert-error">{{ errorMessage() }}</div>
      }

      @if (canCreate() && showForm()) {
        <section class="iq-card">
          <h2 class="m-0 mb-3 font-display text-base font-semibold">Create Vendor</h2>
          <form
            [formGroup]="vendorForm"
            (ngSubmit)="createVendor()"
            class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3">
            <div>
              <label class="iq-label" for="v-code">Vendor Code</label>
              <input
                id="v-code"
                type="text"
                class="iq-input font-mono"
                formControlName="vendorCode"
                placeholder="VND-001" />
            </div>
            <div>
              <label class="iq-label" for="v-legal">Legal Name *</label>
              <input id="v-legal" type="text" class="iq-input" formControlName="legalName" />
              <app-field-error [control]="vendorForm.controls.legalName" label="Legal Name" />
            </div>
            <div>
              <label class="iq-label" for="v-country">Country (ISO-2)</label>
              <input
                id="v-country"
                type="text"
                class="iq-input font-mono"
                formControlName="countryCode"
                maxlength="2" />
            </div>
            <div>
              <label class="iq-label" for="v-currency">Currency (ISO-3)</label>
              <input
                id="v-currency"
                type="text"
                class="iq-input font-mono"
                formControlName="defaultCurrencyCode"
                maxlength="3" />
            </div>
            <div class="col-span-full">
              <button type="submit" class="iq-btn iq-btn-primary" [disabled]="vendorForm.invalid">
                Save Vendor
              </button>
            </div>
          </form>
        </section>
      }

      @if (vendors().length === 0) {
        <app-empty-state
          title="No vendors configured"
          message="Add vendor master records to associate uploaded invoices and purchase orders."
          icon="storefront" />
      } @else {
        <div class="iq-table-wrap">
          <table class="iq-table">
            <thead>
              <tr>
                <th>Code</th>
                <th>Legal Name</th>
                <th>Country</th>
                <th>Currency</th>
                <th>Status</th>
              </tr>
            </thead>
            <tbody>
              @for (v of vendors(); track v.id) {
                <tr>
                  <td class="font-mono">{{ v.vendorCode || '—' }}</td>
                  <td>{{ v.legalName }}</td>
                  <td class="font-mono">{{ v.countryCode }}</td>
                  <td class="font-mono">{{ v.defaultCurrencyCode }}</td>
                  <td><app-status-badge [status]="v.status" /></td>
                </tr>
              }
            </tbody>
          </table>
        </div>
      }
    </div>
  `,
})
export class VendorsComponent implements OnInit {
  private readonly http = inject(HttpClient);
  private readonly fb = inject(NonNullableFormBuilder);
  private readonly auth = inject(AuthService);

  readonly canCreate = computed(() => this.auth.hasAnyRole('ADMIN', 'MANAGER'));

  readonly vendors = signal<Vendor[]>([]);
  readonly showForm = signal(false);
  readonly errorMessage = signal<string | null>(null);

  readonly vendorForm = this.fb.group({
    vendorCode: ['', [Validators.maxLength(64)]],
    legalName: ['', [Validators.required, Validators.maxLength(255)]],
    countryCode: ['IN', [Validators.minLength(2), Validators.maxLength(2)]],
    defaultCurrencyCode: ['INR', [Validators.minLength(3), Validators.maxLength(3)]],
  });

  ngOnInit(): void {
    this.loadVendors();
  }

  loadVendors(): void {
    this.http.get<PageResponse<Vendor>>('/api/v1/vendors').subscribe({
      next: (page) => this.vendors.set(page.content),
      error: (err) => this.errorMessage.set(extractApiErrorMessage(err, 'Failed to load vendors')),
    });
  }

  createVendor(): void {
    if (this.vendorForm.invalid) {
      return;
    }
    this.errorMessage.set(null);
    this.http.post<Vendor>('/api/v1/vendors', this.vendorForm.getRawValue()).subscribe({
      next: () => {
        this.showForm.set(false);
        this.vendorForm.reset({ countryCode: 'IN', defaultCurrencyCode: 'INR' });
        this.loadVendors();
      },
      error: (err) => this.errorMessage.set(extractApiErrorMessage(err, 'Failed to create vendor')),
    });
  }

  formatJson(val: Record<string, unknown>): string {
    return JSON.stringify(val);
  }
}
