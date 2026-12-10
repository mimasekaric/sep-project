import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';

import { errorMessage } from '../../core/api.service';
import { AuthService } from '../../core/auth.service';

@Component({
  selector: 'app-login',
  imports: [ReactiveFormsModule],
  template: `
    <section class="auth-card card">
      <h1>Log in</h1>
      <p class="muted">PSP Dashboard for the PSP administrator and client administrators.</p>

      @if (auth.notice(); as notice) {
        <p class="alert info" role="status">{{ notice }}</p>
      }
      @if (error(); as message) {
        <p class="alert error" role="alert">{{ message }}</p>
      }

      <form [formGroup]="form" (ngSubmit)="submit()">
        <label class="field">
          <span>Username</span>
          <input formControlName="username" autocomplete="username" />
        </label>
        <label class="field">
          <span>Password</span>
          <input type="password" formControlName="password" autocomplete="current-password" />
        </label>
        <button type="submit" class="button full" [disabled]="form.invalid || loading()">
          {{ loading() ? 'Logging in…' : 'Log in' }}
        </button>
      </form>
    </section>
  `,
})
export class LoginPage {
  protected readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  protected readonly loading = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly form = inject(FormBuilder).nonNullable.group({
    username: ['', Validators.required],
    password: ['', Validators.required],
  });

  protected submit(): void {
    const { username, password } = this.form.getRawValue();
    this.loading.set(true);
    this.error.set(null);
    this.auth.login(username.trim(), password).subscribe({
      next: () => this.router.navigateByUrl(this.auth.homeUrl()),
      error: (e) => {
        this.error.set(errorMessage(e));
        this.form.controls.password.reset();
        this.loading.set(false);
      },
    });
  }
}
