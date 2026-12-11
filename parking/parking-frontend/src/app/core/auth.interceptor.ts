import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, throwError } from 'rxjs';

import { AuthService } from './auth.service';

/** Adds "Authorization: Bearer <token>" to every API call. A 401 means the token expired: log out. */
export const authInterceptor: HttpInterceptorFn = (request, next) => {
  const auth = inject(AuthService);
  const token = auth.token;
  const withToken = token
    ? request.clone({ setHeaders: { Authorization: `Bearer ${token}` } })
    : request;

  return next(withToken).pipe(
    catchError((error: HttpErrorResponse) => {
      // on the login page a 401 just means a wrong password
      if (error.status === 401 && !request.url.endsWith('/api/auth/login')) {
        auth.logout('Your session has expired. Please log in again.');
      }
      return throwError(() => error);
    }),
  );
};
