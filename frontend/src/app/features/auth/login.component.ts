import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { extractApiErrorMessage } from '../../core/api/api-error.util';
import { AuthService } from '../../core/auth/auth.service';

@Component({
  selector: 'app-login',
  standalone: true,
  imports: [ReactiveFormsModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="min-h-screen flex items-center justify-center p-6 bg-surface">
      <div
        class="w-full max-w-[460px] bg-surface-lowest border border-outline-variant/75 rounded-xl p-7 flex flex-col gap-5">
        <div class="flex items-center gap-3">
          <div
            class="w-10 h-10 rounded-lg bg-primary text-on-primary flex items-center justify-center text-[22px]">
            <span class="material-symbols-outlined" aria-hidden="true">receipt_long</span>
          </div>
          <div>
            <h1 class="m-0 font-display text-[22px] font-semibold">InvoiceIQ</h1>
            <p class="m-0 mt-0.5 text-xs text-on-surface-variant">
              Multi-tenant Accounts Payable Platform
            </p>
          </div>
        </div>

        <div class="grid grid-cols-2 gap-1.5 p-1 bg-surface-low rounded-lg" role="tablist">
          <button
            type="button"
            role="tab"
            class="border-0 py-2 rounded-md cursor-pointer transition-colors"
            [class]="
              mode() === 'login'
                ? 'bg-surface-lowest text-primary font-semibold'
                : 'bg-transparent text-on-surface-variant font-medium'
            "
            [attr.aria-selected]="mode() === 'login'"
            (click)="switchMode('login')">
            Sign In
          </button>
          <button
            type="button"
            role="tab"
            class="border-0 py-2 rounded-md cursor-pointer transition-colors"
            [class]="
              mode() === 'register'
                ? 'bg-surface-lowest text-primary font-semibold'
                : 'bg-transparent text-on-surface-variant font-medium'
            "
            [attr.aria-selected]="mode() === 'register'"
            (click)="switchMode('register')">
            Onboard Organization
          </button>
        </div>

        @if (errorMessage()) {
          <div class="iq-alert-error">{{ errorMessage() }}</div>
        }

        @if (mode() === 'login') {
          <form [formGroup]="loginForm" (ngSubmit)="submitLogin()" class="flex flex-col gap-3.5">
            <div>
              <label class="iq-label" for="login-email">Work Email</label>
              <input
                id="login-email"
                type="email"
                class="iq-input"
                formControlName="email"
                placeholder="finance@company.com" />
            </div>
            <div>
              <label class="iq-label" for="login-password">Password</label>
              <input
                id="login-password"
                type="password"
                class="iq-input"
                formControlName="password" />
            </div>
            <button
              type="submit"
              class="iq-btn iq-btn-primary w-full"
              [disabled]="loginForm.invalid || loading()">
              {{ loading() ? 'Signing in...' : 'Sign In' }}
            </button>
          </form>
        } @else {
          <form
            [formGroup]="registerForm"
            (ngSubmit)="submitRegister()"
            class="flex flex-col gap-3.5">
            <div>
              <label class="iq-label" for="reg-name">Your Name</label>
              <input id="reg-name" type="text" class="iq-input" formControlName="displayName" />
            </div>
            <div>
              <label class="iq-label" for="reg-email">Work Email</label>
              <input id="reg-email" type="email" class="iq-input" formControlName="email" />
            </div>
            <div>
              <label class="iq-label" for="reg-password">Password (min 10 chars)</label>
              <input
                id="reg-password"
                type="password"
                class="iq-input"
                formControlName="password" />
            </div>
            <div class="grid grid-cols-2 gap-3">
              <div>
                <label class="iq-label" for="reg-org">Organization Name</label>
                <input
                  id="reg-org"
                  type="text"
                  class="iq-input"
                  formControlName="organizationName" />
              </div>
              <div>
                <label class="iq-label" for="reg-slug">Organization Slug</label>
                <input
                  id="reg-slug"
                  type="text"
                  class="iq-input font-mono"
                  formControlName="organizationSlug"
                  placeholder="acme-corp" />
              </div>
            </div>
            <div class="grid grid-cols-2 gap-3">
              <div>
                <label class="iq-label" for="reg-country">Country (ISO-2)</label>
                <input
                  id="reg-country"
                  type="text"
                  class="iq-input font-mono"
                  formControlName="defaultCountryCode"
                  maxlength="2" />
              </div>
              <div>
                <label class="iq-label" for="reg-currency">Currency (ISO-3)</label>
                <input
                  id="reg-currency"
                  type="text"
                  class="iq-input font-mono"
                  formControlName="defaultCurrencyCode"
                  maxlength="3" />
              </div>
            </div>
            <button
              type="submit"
              class="iq-btn iq-btn-primary w-full"
              [disabled]="registerForm.invalid || loading()">
              {{ loading() ? 'Creating Organization...' : 'Create Organization & Sign In' }}
            </button>
          </form>
        }
      </div>
    </div>
  `,
})
export class LoginComponent {
  private readonly fb = inject(NonNullableFormBuilder);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  readonly mode = signal<'login' | 'register'>('login');
  readonly loading = signal(false);
  readonly errorMessage = signal<string | null>(null);

  readonly loginForm = this.fb.group({
    email: ['', [Validators.required, Validators.email]],
    password: ['', [Validators.required]],
  });

  readonly registerForm = this.fb.group({
    displayName: ['', [Validators.required, Validators.maxLength(255)]],
    email: ['', [Validators.required, Validators.email]],
    password: ['', [Validators.required, Validators.minLength(10)]],
    organizationName: ['', [Validators.required, Validators.maxLength(255)]],
    organizationSlug: ['', [Validators.required, Validators.pattern(/^[a-z0-9]+(?:-[a-z0-9]+)*$/)]],
    defaultCountryCode: [
      'IN',
      [Validators.required, Validators.minLength(2), Validators.maxLength(2)],
    ],
    defaultCurrencyCode: [
      'INR',
      [Validators.required, Validators.minLength(3), Validators.maxLength(3)],
    ],
  });

  switchMode(next: 'login' | 'register'): void {
    this.mode.set(next);
    this.errorMessage.set(null);
  }

  submitLogin(): void {
    if (this.loginForm.invalid || this.loading()) {
      return;
    }
    this.loading.set(true);
    this.errorMessage.set(null);
    this.auth.login(this.loginForm.getRawValue()).subscribe({
      next: () => {
        this.loading.set(false);
        void this.router.navigate(['/dashboard']);
      },
      error: (err) => {
        this.loading.set(false);
        this.errorMessage.set(extractApiErrorMessage(err, 'Invalid credentials'));
      },
    });
  }

  submitRegister(): void {
    if (this.registerForm.invalid || this.loading()) {
      return;
    }
    this.loading.set(true);
    this.errorMessage.set(null);
    this.auth.register(this.registerForm.getRawValue()).subscribe({
      next: () => {
        this.loading.set(false);
        void this.router.navigate(['/dashboard']);
      },
      error: (err) => {
        this.loading.set(false);
        this.errorMessage.set(extractApiErrorMessage(err, 'Registration failed'));
      },
    });
  }
}
