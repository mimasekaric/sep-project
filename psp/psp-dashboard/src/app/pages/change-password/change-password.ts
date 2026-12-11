import { Component, computed, inject, signal } from '@angular/core';
import { AbstractControl, FormBuilder, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';
import { Router } from '@angular/router';

import { errorMessage } from '../../core/api.service';
import { AuthService } from '../../core/auth.service';

/** Same rules as PasswordPolicy in client-service (PCI DSS 8.3.6); the server checks them again. */
function passwordPolicy(control: AbstractControl): ValidationErrors | null {
  const value = control.value as string;
  if (!value) return null;
  if (value.length < 12) return { policy: 'At least 12 characters' };
  if (!/[a-zA-Z]/.test(value) || !/\d/.test(value)) return { policy: 'Use both letters and digits' };
  return null;
}

@Component({
  selector: 'app-change-password',
  imports: [ReactiveFormsModule],
  template: `
    <section class="auth-card card">
      <h1>{{ forced() ? 'Set your password' : 'Change password' }}</h1>
      @if (forced()) {
        <p class="muted">
          You logged in with a temporary password. Choose your own password before you continue.
        </p>
      }
      @if (error(); as message) {
        <p class="alert error" role="alert">{{ message }}</p>
      }

      <form [formGroup]="form" (ngSubmit)="submit()">
        <label class="field">
          <span>{{ forced() ? 'Temporary password' : 'Current password' }}</span>
          <input type="password" formControlName="currentPassword" autocomplete="current-password" />
        </label>
        <label class="field">
          <span>New password</span>
          <input type="password" formControlName="newPassword" autocomplete="new-password" />
          <small class="hint">At least 12 characters, letters and digits, not your username.</small>
          @if (form.controls.newPassword.touched && form.controls.newPassword.errors?.['policy']; as rule) {
            <small class="field-error">{{ rule }}</small>
          }
        </label>
        <label class="field">
          <span>Repeat new password</span>
          <input type="password" formControlName="repeatPassword" autocomplete="new-password" />
          @if (form.controls.repeatPassword.touched && form.errors?.['mismatch']) {
            <small class="field-error">The passwords are not the same</small>
          }
        </label>
        <button type="submit" class="button full" [disabled]="form.invalid || loading()">
          {{ loading() ? 'Saving…' : 'Save password' }}
        </button>
      </form>
    </section>
  `,
})
export class ChangePasswordPage {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  protected readonly forced = computed(() => this.auth.step() === 'PASSWORD_CHANGE');
  protected readonly loading = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly form = inject(FormBuilder).nonNullable.group(
    {
      currentPassword: ['', Validators.required],
      newPassword: ['', [Validators.required, passwordPolicy]],
      repeatPassword: ['', Validators.required],
    },
    {
      validators: (group: AbstractControl) =>
        group.get('newPassword')?.value === group.get('repeatPassword')?.value ? null : { mismatch: true },
    },
  );

  protected submit(): void {
    const { currentPassword, newPassword } = this.form.getRawValue();
    this.loading.set(true);
    this.error.set(null);
    this.auth.changePassword(currentPassword, newPassword).subscribe({
      next: () => this.router.navigateByUrl(this.auth.homeUrl()),
      error: (e) => {
        this.error.set(errorMessage(e));
        this.loading.set(false);
      },
    });
  }
}
