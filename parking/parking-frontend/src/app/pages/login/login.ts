import { Component, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';

import { errorMessage } from '../../core/api.service';
import { AuthService } from '../../core/auth.service';

@Component({
  selector: 'app-login',
  imports: [FormsModule, RouterLink],
  template: `
    <h1>Log in</h1>
    @if (auth.message()) {
      <p class="info">{{ auth.message() }}</p>
    }
    <form (ngSubmit)="submit()">
      <label>Email <input name="email" type="email" [(ngModel)]="email" required /></label>
      <label>Password <input name="password" type="password" [(ngModel)]="password" required /></label>
      @if (error()) {
        <p class="error">{{ error() }}</p>
      }
      <button type="submit" [disabled]="busy()">Log in</button>
    </form>
    <p>No account? <a routerLink="/register">Register</a></p>
  `,
})
export class LoginPage {
  protected readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  /** Page to go back to after login (query parameter, set by authGuard). */
  readonly returnUrl = input<string>();

  protected email = '';
  protected password = '';
  protected readonly error = signal('');
  protected readonly busy = signal(false);

  submit(): void {
    this.busy.set(true);
    this.error.set('');
    this.auth.login(this.email, this.password).subscribe({
      next: () => this.router.navigateByUrl(this.returnUrl() || '/parking'),
      error: (e) => {
        this.error.set(errorMessage(e)); // wrong password (401) or account locked (423)
        this.busy.set(false);
      },
    });
  }
}
