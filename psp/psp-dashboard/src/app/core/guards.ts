import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';

import { AuthService } from './auth.service';
import { AuthStep, Role } from './models';

/** Pages of one role; a user who has not finished the login (password change, MFA) is sent to that step. */
export function roleGuard(role: Role): CanActivateFn {
  return () => {
    const auth = inject(AuthService);
    const router = inject(Router);
    if (!auth.isAuthenticated()) return router.parseUrl(auth.homeUrl());
    return auth.user()?.role === role ? true : router.parseUrl(auth.homeUrl());
  };
}

/** A page of the login flow, open only in the given steps. */
export function stepGuard(...steps: AuthStep[]): CanActivateFn {
  return () => {
    const auth = inject(AuthService);
    const step = auth.step();
    return step !== null && steps.includes(step) ? true : inject(Router).parseUrl(auth.homeUrl());
  };
}

export const guestGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  return auth.isLoggedIn() ? inject(Router).parseUrl(auth.homeUrl()) : true;
};

export const homeGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  return inject(Router).parseUrl(auth.homeUrl());
};
