import { Component, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';

import { errorMessage } from '../../core/api.service';
import { AuthService } from '../../core/auth.service';
import { MfaSetupResponse } from '../../core/models';
import { SecretField } from '../../shared/secret-field';

/** First login: pairing of an Authenticator app (PCI DSS 8.4, MFA for access to the PSP Dashboard). */
@Component({
  selector: 'app-mfa-setup',
  imports: [ReactiveFormsModule, SecretField],
  template: `
    <section class="auth-card card mfa-card">
      <h1>Set up two-step login</h1>
      <p class="muted">
        Every login needs a code from an Authenticator app on your phone (Google Authenticator, Microsoft
        Authenticator or similar).
      </p>

      @if (error(); as message) {
        <p class="alert error" role="alert">{{ message }}</p>
      }

      @if (setup(); as s) {
        <ol class="steps">
          <li>Open the app and scan this QR code.</li>
        </ol>
        <img class="qr" [src]="s.qrCode" alt="QR code for the Authenticator app" width="220" height="220" />
        <details class="manual">
          <summary>Can't scan it? Enter the key by hand</summary>
          <app-secret-field label="Key" [value]="s.secret" />
        </details>
        <ol class="steps" start="2">
          <li>Enter the 6-digit code the app shows.</li>
        </ol>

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
            {{ loading() ? 'Checking…' : 'Confirm and continue' }}
          </button>
        </form>
      } @else if (!error()) {
        <p class="muted">Preparing…</p>
      }
    </section>
  `,
})
export class MfaSetupPage implements OnInit {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  protected readonly setup = signal<MfaSetupResponse | null>(null);
  protected readonly loading = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly form = inject(FormBuilder).nonNullable.group({
    code: ['', [Validators.required, Validators.pattern(/^\d{6}$/)]],
  });

  ngOnInit(): void {
    this.auth.startMfaSetup().subscribe({
      next: (setup) => this.setup.set(setup),
      error: (e) => this.error.set(errorMessage(e)),
    });
  }

  protected submit(): void {
    this.loading.set(true);
    this.error.set(null);
    this.auth.confirmMfaSetup(this.form.getRawValue().code).subscribe({
      next: () => this.router.navigateByUrl(this.auth.homeUrl()),
      error: (e) => {
        this.error.set(errorMessage(e));
        this.form.reset();
        this.loading.set(false);
      },
    });
  }
}
