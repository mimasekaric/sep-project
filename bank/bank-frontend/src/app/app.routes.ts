import { Routes } from '@angular/router';

import { PaymentForm } from './payment/payment-form/payment-form';
import { QrPage } from './qr/qr-page/qr-page';

export const routes: Routes = [
  { path: 'pay/:paymentId', component: PaymentForm },
  { path: 'qr/:paymentId', component: QrPage },
];
