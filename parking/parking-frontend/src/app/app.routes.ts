import { Routes } from '@angular/router';

import { authGuard, guestGuard } from './core/auth.guard';

export const routes: Routes = [
  {
    path: 'login',
    canActivate: [guestGuard],
    title: 'Log in · Parking',
    loadComponent: () => import('./pages/login/login').then((m) => m.LoginPage),
  },
  {
    path: 'register',
    canActivate: [guestGuard],
    title: 'Register · Parking',
    loadComponent: () => import('./pages/register/register').then((m) => m.RegisterPage),
  },
  {
    path: 'parking',
    canActivate: [authGuard],
    title: 'Start parking · Parking',
    loadComponent: () =>
      import('./pages/start-parking/start-parking').then((m) => m.StartParkingPage),
  },
  {
    path: 'active',
    canActivate: [authGuard],
    title: 'Active parking · Parking',
    loadComponent: () =>
      import('./pages/active-parking/active-parking').then((m) => m.ActiveParkingPage),
  },
  {
    path: 'vehicles',
    canActivate: [authGuard],
    title: 'My vehicles · Parking',
    loadComponent: () => import('./pages/vehicles/vehicles').then((m) => m.VehiclesPage),
  },
  {
    path: 'history',
    canActivate: [authGuard],
    title: 'History · Parking',
    loadComponent: () => import('./pages/history/history').then((m) => m.HistoryPage),
  },
  // where the PSP sends the buyer back: SUCCESS_URL, FAILED_URL, ERROR_URL (same page, it asks the backend)
  {
    path: 'payment/:result',
    canActivate: [authGuard],
    title: 'Payment · Parking',
    loadComponent: () =>
      import('./pages/payment-result/payment-result').then((m) => m.PaymentResultPage),
  },
  { path: '', pathMatch: 'full', redirectTo: 'parking' },
  { path: '**', redirectTo: 'parking' },
];
