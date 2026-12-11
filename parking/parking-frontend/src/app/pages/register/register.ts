import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';

import { errorMessage } from '../../core/api.service';
import { AuthService } from '../../core/auth.service';
import { RegisterRequest } from '../../core/models';

@Component({
  selector: 'app-register',
  imports: [FormsModule, RouterLink],
  template: `
    <h1>Register</h1>
    <form (ngSubmit)="submit()">
      <label>First name <input name="firstName" [(ngModel)]="form.firstName" required /></label>
      <label>Last name <input name="lastName" [(ngModel)]="form.lastName" required /></label>
      <label>Email <input name="email" type="email" [(ngModel)]="form.email" required /></label>
      <label>
        Password <input name="password" type="password" [(ngModel)]="form.password" required />
        <small>At least 12 characters, with letters and digits.</small>
      </label>
      @if (error()) {
        <p class="error">{{ error() }}</p>
      }
      <button type="submit" [disabled]="busy()">Register</button>
    </form>
    <p>Already have an account? <a routerLink="/login">Log in</a></p>
  `,
})
export class RegisterPage {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  protected form: RegisterRequest = { firstName: '', lastName: '', email: '', password: '' };
  protected readonly error = signal('');
  protected readonly busy = signal(false);

  /** The password rules are checked by user-service; its message is shown here. */
  submit(): void {
    this.busy.set(true);
    this.error.set('');
    this.auth.register(this.form).subscribe({
      next: () => {
        this.auth.message.set('Registration successful. You can log in now.');
        this.router.navigateByUrl('/login');
      },
      error: (e) => {
        this.error.set(errorMessage(e));
        this.busy.set(false);
      },
    });
  }
}
