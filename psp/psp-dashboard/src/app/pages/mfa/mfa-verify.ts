import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';

import { errorMessage } from '../../core/api.service';
import { AuthService } from '../../core/auth.service';

/** Second login step: the code from the paired Authenticator app. */
@Component({
  selector: 'app-mfa-verify',
  imports: [ReactiveFormsModule],
  template: `
    <section class="auth-card card">
      <h1>Verification code</h1>
      <p class="muted">Enter the 6-digit code from the Authenticator app on your phone.</p>

      @if (error(); as message) {
        <p class="alert error" role="alert">{{ message }}</p>
      }

      <form [formGroup]="form" (ngSubmit)="submit()">
        <label class="field">
          <span>Code</span>
          <input
            class="code-input"
            formControlName="code"
            inputmode="numeric"
            autocomplete="one-time-code"
            maxlength="6"
            placeholder="000000"
          />
        </label>
        <button type="submit" class="button full" [disabled]="form.invalid || loading()">
          {{ loading() ? 'Checking…' : 'Log in' }}
        </button>
      </form>
      <p class="muted small-print">Lost your phone? Ask the PSP administrator to reset two-step login.</p>
    </section>
  `,
})
export class MfaVerifyPage {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  protected readonly loading = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly form = inject(FormBuilder).nonNullable.group({
    code: ['', [Validators.required, Validators.pattern(/^\d{6}$/)]],
  });

  protected submit(): void {
    this.loading.set(true);
    this.error.set(null);
    this.auth.verifyMfa(this.form.getRawValue().code).subscribe({
      next: () => this.router.navigateByUrl(this.auth.homeUrl()),
      error: (e) => {
        this.error.set(errorMessage(e));
        this.form.reset();
        this.loading.set(false);
      },
    });
  }
}
