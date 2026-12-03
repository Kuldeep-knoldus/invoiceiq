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
import { RouterLink } from '@angular/router';
import { extractApiErrorMessage } from '../../core/api/api-error.util';
import { PageResponse, PurchaseOrder, Vendor } from '../../core/api/api.models';
import { AuthService } from '../../core/auth/auth.service';
import { EmptyStateComponent } from '../../shared/components/empty-state/empty-state.component';
import { FieldErrorComponent } from '../../shared/components/field-error/field-error.component';
import { MoneyDisplayComponent } from '../../shared/components/money-display/money-display.component';
import { StatusBadgeComponent } from '../../shared/components/status-badge/status-badge.component';

@Component({
  selector: 'app-purchase-orders',
  standalone: true,
  imports: [
    RouterLink,
    ReactiveFormsModule,
    StatusBadgeComponent,
    MoneyDisplayComponent,
    EmptyStateComponent,
    FieldErrorComponent,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="flex flex-col gap-4">
      <header class="flex justify-between items-center gap-3 flex-wrap">
        <div>
          <h1 class="m-0 font-display text-[26px] font-semibold">Purchase Orders</h1>
          <p class="m-0 mt-1 text-xs text-on-surface-variant">
            Manage purchase orders and line-item tolerances for invoice matching.
          </p>
        </div>
        @if (canCreate()) {
          <button type="button" class="iq-btn iq-btn-primary" (click)="showForm.set(!showForm())">
            {{ showForm() ? 'Close Form' : 'New Purchase Order' }}
          </button>
        }
      </header>

      @if (errorMessage()) {
        <div class="iq-alert-error">{{ errorMessage() }}</div>
      }
      @if (generatedInvoice(); as gen) {
        <div
          class="px-4 py-3 rounded-lg bg-success-container text-on-success-container text-sm flex items-center justify-between gap-3 flex-wrap"
          role="status">
          <span>
            Order placed and PDF invoice
            <strong class="font-mono">{{ gen.number }}</strong> generated in
            <strong>NEEDS_REVIEW</strong> state.
          </span>
          <a
            [routerLink]="['/invoices', gen.id]"
            class="iq-btn iq-btn-primary py-1 px-3 text-xs no-underline">
            Review Invoice
          </a>
        </div>
      }

      @if (canCreate() && showForm()) {
        <section class="iq-card">
          <h2 class="m-0 mb-3 font-display text-base font-semibold">Create Purchase Order</h2>
          <form
            [formGroup]="poForm"
            (ngSubmit)="createPo()"
            class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3">
            <div>
              <label class="iq-label" for="po-vendor">Vendor *</label>
              <select id="po-vendor" class="iq-select" formControlName="vendorId">
                <option value="">Select vendor...</option>
                @for (v of vendors(); track v.id) {
                  <option [value]="v.id">{{ v.legalName }}</option>
                }
              </select>
              <app-field-error [control]="poForm.controls.vendorId" label="Vendor" />
            </div>
            <div>
              <label class="iq-label" for="po-num">PO Number *</label>
              <input
                id="po-num"
                type="text"
                class="iq-input font-mono"
                formControlName="poNumber"
                placeholder="PO-2026-001" />
              <app-field-error [control]="poForm.controls.poNumber" label="PO Number" />
            </div>
            <div>
              <label class="iq-label" for="po-date">Order Date *</label>
              <input id="po-date" type="date" class="iq-input" formControlName="orderDate" />
              <app-field-error [control]="poForm.controls.orderDate" label="Order Date" />
            </div>
            <div>
              <label class="iq-label" for="po-desc">Line 1 Description *</label>
              <input id="po-desc" type="text" class="iq-input" formControlName="description" />
              <app-field-error [control]="poForm.controls.description" label="Description" />
            </div>
            <div>
              <label class="iq-label" for="po-code">Item Code</label>
              <input
                id="po-code"
                type="text"
                class="iq-input font-mono"
                formControlName="itemCode" />
            </div>
            <div>
              <label class="iq-label" for="po-qty">Quantity *</label>
              <input
                id="po-qty"
                type="number"
                step="0.01"
                class="iq-input font-mono"
                formControlName="orderedQuantity" />
              <app-field-error [control]="poForm.controls.orderedQuantity" label="Quantity" />
            </div>
            <div>
              <label class="iq-label" for="po-price">Unit Price *</label>
              <input
                id="po-price"
                type="number"
                step="0.01"
                class="iq-input font-mono"
                formControlName="unitPrice" />
              <app-field-error [control]="poForm.controls.unitPrice" label="Unit Price" />
            </div>
            <div class="col-span-full">
              <button type="submit" class="iq-btn iq-btn-primary" [disabled]="poForm.invalid">
                Create Purchase Order
              </button>
            </div>
          </form>
        </section>
      }

      @if (orders().length === 0) {
        <app-empty-state
          title="No purchase orders yet"
          message="Create a purchase order to match against uploaded vendor invoices."
          icon="shopping_cart" />
      } @else {
        <div class="iq-table-wrap">
          <table class="iq-table">
            <thead>
              <tr>
                <th>PO Number</th>
                <th>Order Date</th>
                <th>Status</th>
                <th>Total Amount</th>
              </tr>
            </thead>
            <tbody>
              @for (po of orders(); track po.id) {
                <tr>
                  <td class="font-mono">{{ po.poNumber }}</td>
                  <td>{{ po.orderDate }}</td>
                  <td><app-status-badge [status]="po.status" /></td>
                  <td>
                    <app-money-display [amount]="po.totalAmount" [currencyCode]="po.currencyCode" />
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
export class PurchaseOrdersComponent implements OnInit {
  private readonly http = inject(HttpClient);
  private readonly fb = inject(NonNullableFormBuilder);
  private readonly auth = inject(AuthService);

  readonly canCreate = computed(() => this.auth.hasAnyRole('ADMIN', 'USER'));

  readonly orders = signal<PurchaseOrder[]>([]);
  readonly vendors = signal<Vendor[]>([]);
  readonly showForm = signal(false);
  readonly errorMessage = signal<string | null>(null);
  readonly generatedInvoice = signal<{ id: string; number: string } | null>(null);

  readonly poForm = this.fb.group({
    vendorId: ['', [Validators.required]],
    poNumber: ['', [Validators.required, Validators.maxLength(128)]],
    orderDate: [new Date().toISOString().slice(0, 10), [Validators.required]],
    description: ['', [Validators.required, Validators.maxLength(512)]],
    itemCode: ['', [Validators.maxLength(128)]],
    orderedQuantity: [1, [Validators.required, Validators.min(0.000001)]],
    unitPrice: [0, [Validators.required, Validators.min(0)]],
  });

  ngOnInit(): void {
    this.loadOrders();
    this.http.get<PageResponse<Vendor>>('/api/v1/vendors', { params: { size: '100' } }).subscribe({
      next: (page) => this.vendors.set(page.content),
    });
  }

  loadOrders(): void {
    this.http.get<PageResponse<PurchaseOrder>>('/api/v1/purchase-orders').subscribe({
      next: (page) => this.orders.set(page.content),
      error: (err) =>
        this.errorMessage.set(extractApiErrorMessage(err, 'Failed to load purchase orders')),
    });
  }

  createPo(): void {
    if (this.poForm.invalid) {
      return;
    }
    this.errorMessage.set(null);
    const v = this.poForm.getRawValue();
    this.http
      .post<PurchaseOrder>('/api/v1/purchase-orders', {
        vendorId: v.vendorId,
        poNumber: v.poNumber,
        orderDate: v.orderDate,
        lines: [
          {
            description: v.description,
            itemCode: v.itemCode || null,
            orderedQuantity: v.orderedQuantity,
            unitPrice: v.unitPrice,
          },
        ],
      })
      .subscribe({
        next: (created) => {
          this.showForm.set(false);
          if (created.generatedInvoiceId && created.generatedInvoiceNumber) {
            this.generatedInvoice.set({
              id: created.generatedInvoiceId,
              number: created.generatedInvoiceNumber,
            });
          }
          window.dispatchEvent(new CustomEvent('invoiceiq:refresh-notifications'));
          this.poForm.reset({
            orderDate: new Date().toISOString().slice(0, 10),
            orderedQuantity: 1,
            unitPrice: 0,
          });
          this.loadOrders();
        },
        error: (err) =>
          this.errorMessage.set(extractApiErrorMessage(err, 'Failed to create purchase order')),
      });
  }
}
