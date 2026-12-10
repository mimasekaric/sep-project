import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Observable, tap } from 'rxjs';

import { AuthStep, CurrentUser, LoginResponse, MfaSetupResponse } from './models';

interface Session {
  token: string;
  expiresAt: string;
  step: AuthStep;
  user: CurrentUser;
}

const STORAGE_KEY = 'psp-dashboard-session';

/** Page of each unfinished login step. */
const STEP_PAGES: Record<Exclude<AuthStep, 'AUTHENTICATED'>, string> = {
  PASSWORD_CHANGE: '/change-password',
  MFA_SETUP: '/mfa/setup',
  MFA_VERIFY: '/mfa/verify',
};

/**
 * Login state of the dashboard.
 * Login is done in steps (password, then a password change on first login, then the Authenticator code, PCI DSS 8.4);
 * every step returns a new token that allows only the next step. The full session lasts 15 minutes (set by the
 * server), a step token 5 minutes. Tokens live in sessionStorage (gone when the tab is closed); there is no refresh
 * token, the user logs in again.
 */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly session = signal<Session | null>(null);
  private expiryTimer: ReturnType<typeof setTimeout> | undefined;

  readonly user = computed(() => this.session()?.user ?? null);
  readonly step = computed(() => this.session()?.step ?? null);
  readonly isLoggedIn = computed(() => this.session() !== null);
  /** Login finished: password and MFA done. */
  readonly isAuthenticated = computed(() => this.session()?.step === 'AUTHENTICATED');
  /** Shown on the login page, e.g. after the session expired. */
  readonly notice = signal<string | null>(null);

  constructor() {
    const stored = sessionStorage.getItem(STORAGE_KEY);
    if (stored) {
      const session = JSON.parse(stored) as Session;
      if (session.step && new Date(session.expiresAt).getTime() > Date.now()) {
        this.start(session);
      } else {
        sessionStorage.removeItem(STORAGE_KEY);
      }
    }
  }

  get token(): string | null {
    return this.session()?.token ?? null;
  }

  login(username: string, password: string): Observable<LoginResponse> {
    return this.next(this.http.post<LoginResponse>('/api/auth/login', { username, password }));
  }

  changePassword(currentPassword: string, newPassword: string): Observable<LoginResponse> {
    return this.next(this.http.post<LoginResponse>('/api/auth/change-password', { currentPassword, newPassword }));
  }

  /** New Authenticator key; calling it again replaces a key that was not confirmed yet. */
  startMfaSetup(): Observable<MfaSetupResponse> {
    return this.http.post<MfaSetupResponse>('/api/auth/mfa/setup', {});
  }

  confirmMfaSetup(code: string): Observable<LoginResponse> {
    return this.next(this.http.post<LoginResponse>('/api/auth/mfa/confirm', { code }));
  }

  verifyMfa(code: string): Observable<LoginResponse> {
    return this.next(this.http.post<LoginResponse>('/api/auth/mfa/verify', { code }));
  }

  logout(notice: string | null = null): void {
    clearTimeout(this.expiryTimer);
    this.session.set(null);
    sessionStorage.removeItem(STORAGE_KEY);
    this.notice.set(notice);
    this.router.navigateByUrl('/login');
  }

  /** Where the user belongs: the page of the unfinished login step, else the home page of the role. */
  homeUrl(): string {
    const session = this.session();
    if (!session) return '/login';
    if (session.step !== 'AUTHENTICATED') return STEP_PAGES[session.step];
    return session.user.role === 'SUPER_ADMIN' ? '/admin/clients' : '/portal';
  }

  private next(request: Observable<LoginResponse>): Observable<LoginResponse> {
    return request.pipe(tap((response) => this.start(response)));
  }

  private start(session: Session): void {
    const { token, expiresAt, step, user } = session;
    const stored: Session = { token, expiresAt, step, user };
    this.session.set(stored);
    this.notice.set(null);
    sessionStorage.setItem(STORAGE_KEY, JSON.stringify(stored));
    clearTimeout(this.expiryTimer);
    const remaining = new Date(expiresAt).getTime() - Date.now();
    const message =
      step === 'AUTHENTICATED'
        ? 'Your session has expired. Please log in again.'
        : 'The login took too long. Please log in again.';
    this.expiryTimer = setTimeout(() => this.logout(message), Math.max(remaining, 0));
  }
}
