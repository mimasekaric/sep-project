import { Routes } from '@angular/router';

import { guestGuard, homeGuard, roleGuard, stepGuard } from './core/guards';

export const routes: Routes = [
  {
    path: 'login',
    canActivate: [guestGuard],
    title: 'Log in · PSP Dashboard',
    loadComponent: () => import('./pages/login/login').then((m) => m.LoginPage),
  },
  {
    path: 'change-password',
    canActivate: [stepGuard('PASSWORD_CHANGE', 'AUTHENTICATED')],
    title: 'Change password · PSP Dashboard',
    loadComponent: () => import('./pages/change-password/change-password').then((m) => m.ChangePasswordPage),
  },
  {
    path: 'mfa/setup',
    canActivate: [stepGuard('MFA_SETUP')],
    title: 'Set up two-step login · PSP Dashboard',
    loadComponent: () => import('./pages/mfa/mfa-setup').then((m) => m.MfaSetupPage),
  },
  {
    path: 'mfa/verify',
    canActivate: [stepGuard('MFA_VERIFY')],
    title: 'Verification code · PSP Dashboard',
    loadComponent: () => import('./pages/mfa/mfa-verify').then((m) => m.MfaVerifyPage),
  },
  {
    path: 'admin',
    canActivate: [roleGuard('SUPER_ADMIN')],
    children: [
      {
        path: 'clients',
        title: 'Clients · PSP Dashboard',
        loadComponent: () => import('./pages/admin/clients/clients').then((m) => m.ClientsPage),
      },
      {
        path: 'clients/new',
        title: 'Register client · PSP Dashboard',
        loadComponent: () => import('./pages/admin/client-new/client-new').then((m) => m.ClientNewPage),
      },
      {
        path: 'clients/:id',
        title: 'Client · PSP Dashboard',
        loadComponent: () => import('./pages/admin/client-detail/client-detail').then((m) => m.ClientDetailPage),
      },
      {
        path: 'payment-methods',
        title: 'Payment methods · PSP Dashboard',
        loadComponent: () =>
          import('./pages/admin/payment-methods/payment-methods').then((m) => m.PaymentMethodsPage),
      },
      { path: '', pathMatch: 'full', redirectTo: 'clients' },
    ],
  },
  {
    path: 'portal',
    canActivate: [roleGuard('CLIENT')],
    title: 'My payment methods · PSP Dashboard',
    loadComponent: () => import('./pages/portal/portal').then((m) => m.PortalPage),
  },
  { path: '', pathMatch: 'full', canActivate: [homeGuard], children: [] },
  { path: '**', redirectTo: '' },
];
