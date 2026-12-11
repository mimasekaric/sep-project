import { Routes } from '@angular/router';

import { CheckoutPage } from './checkout/checkout-page/checkout-page';
import { ResultPage } from './checkout/result-page/result-page';

export const routes: Routes = [
  { path: 'checkout/:id', component: CheckoutPage },
  { path: 'result/:paymentId', component: ResultPage },
];