import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, throwError } from 'rxjs';

import { AuthService } from './auth.service';

/** Endpoints that check a password or an MFA code: their 401 means a wrong value, not a lost session. */
const CREDENTIAL_CHECKS = ['/api/auth/login', '/api/auth/mfa/confirm', '/api/auth/mfa/verify'];

/** Adds the bearer token to API calls; a 401 on any other call ends the session. */
export const authInterceptor: HttpInterceptorFn = (request, next) => {
  const auth = inject(AuthService);
  const token = auth.token;
  const isLogin = request.url.endsWith('/api/auth/login');
  const checksCredentials = CREDENTIAL_CHECKS.some((path) => request.url.endsWith(path));
  const authorized =
    token && request.url.startsWith('/api/') && !isLogin
      ? request.clone({ setHeaders: { Authorization: `Bearer ${token}` } })
      : request;

  return next(authorized).pipe(
    catchError((error: HttpErrorResponse) => {
      if (error.status === 401 && !checksCredentials && auth.isLoggedIn()) {
        auth.logout('Your session has expired. Please log in again.');
      }
      return throwError(() => error);
    }),
  );
};
