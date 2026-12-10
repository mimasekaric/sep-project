import { Routes } from '@angular/router';

import { CheckoutPage } from './checkout/checkout-page/checkout-page';

export const routes: Routes = [
  { path: 'checkout/:id', component: CheckoutPage },
];