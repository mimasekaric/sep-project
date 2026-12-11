import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Observable, tap } from 'rxjs';

import { RegisterRequest, TokenResponse } from './models';

/**
 * Keeps the login token. It is stored in sessionStorage: it survives the redirect to the PSP and back
 * (same browser tab), and is gone when the tab is closed.
 */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);

  /** Shown on the login page after an automatic logout. */
  readonly message = signal('');

  get token(): string | null {
    const token = sessionStorage.getItem('token');
    const expiresAt = Number(sessionStorage.getItem('expiresAt'));
    return token && Date.now() < expiresAt ? token : null;
  }

  isLoggedIn(): boolean {
    return this.token !== null;
  }

  login(email: string, password: string): Observable<TokenResponse> {
    return this.http.post<TokenResponse>('/api/auth/login', { email, password }).pipe(
      tap((response) => {
        sessionStorage.setItem('token', response.accessToken);
        sessionStorage.setItem('expiresAt', String(Date.now() + response.expiresIn * 1000));
        this.message.set('');
      }),
    );
  }

  register(request: RegisterRequest): Observable<unknown> {
    return this.http.post('/api/auth/register', request);
  }

  logout(message = ''): void {
    sessionStorage.removeItem('token');
    sessionStorage.removeItem('expiresAt');
    this.message.set(message);
    this.router.navigateByUrl('/login');
  }
}
