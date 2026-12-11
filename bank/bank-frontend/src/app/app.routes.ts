import { Routes } from '@angular/router';

import { PaymentForm } from './payment/payment-form/payment-form';

export const routes: Routes = [
  { path: 'pay/:paymentId', component: PaymentForm },
];