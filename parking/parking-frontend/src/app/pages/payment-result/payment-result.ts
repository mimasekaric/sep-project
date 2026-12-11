import { DecimalPipe } from '@angular/common';
import { Component, OnDestroy, OnInit, inject, input, signal } from '@angular/core';
import { RouterLink } from '@angular/router';

import { ParkingApi, errorMessage } from '../../core/api.service';
import { Order } from '../../core/models';

/**
 * SUCCESS / FAILED / ERROR page where the PSP sends the buyer back (/payment/success?merchantOrderId=...).
 * The URL can be opened or changed by anyone, so the page does NOT trust it: it asks our backend for the real
 * order status (set only by the signed PSP webhook).
 */
@Component({
  selector: 'app-payment-result',
  imports: [DecimalPipe, RouterLink],
  template: `
    @if (order(); as o) {
      @switch (o.status) {
        @case ('PAID') {
          <h1 class="ok">Payment successful</h1>
          <p>Parking for {{ o.licensePlate }} in {{ o.zoneName }} is active ({{ o.durationMinutes }} min).</p>
          <p><a routerLink="/active">See active parking</a></p>
        }
        @case ('PENDING') {
          <h1>Payment is being processed</h1>
          <p>We are waiting for the confirmation from the payment provider. This page checks again by itself.</p>
        }
        @case ('ERROR') {
          <h1 class="error">Payment error</h1>
          <p>Something went wrong with the payment. Parking was not started. Try again.</p>
          <p><a routerLink="/parking">Start parking</a></p>
        }
        @default {
          <h1 class="error">Payment failed</h1>
          <p>The payment was not completed. Parking was not started.</p>
          <p><a routerLink="/parking">Try again</a></p>
        }
      }
      <p><small>Order {{ o.merchantOrderId }} · {{ o.amount | number: '1.2-2' }} {{ o.currency }}</small></p>
    }
    @if (error()) {
      <p class="error">{{ error() }}</p>
    }
  `,
})
export class PaymentResultPage implements OnInit, OnDestroy {
  private readonly api = inject(ParkingApi);

  /** From the URL query (?merchantOrderId=...), filled by the router (withComponentInputBinding). */
  readonly merchantOrderId = input<string>();

  protected readonly order = signal<Order | null>(null);
  protected readonly error = signal('');
  private timer?: ReturnType<typeof setInterval>;

  ngOnInit(): void {
    if (!this.merchantOrderId()) {
      this.error.set('Unknown order.');
      return;
    }
    this.load();
    // the webhook can come a bit after the redirect: check again every 3 s while the order is still PENDING
    this.timer = setInterval(() => {
      if (this.order()?.status === 'PENDING') this.load();
    }, 3000);
  }

  ngOnDestroy(): void {
    clearInterval(this.timer);
  }

  private load(): void {
    this.api.order(this.merchantOrderId()!).subscribe({
      next: (order) => this.order.set(order),
      error: (e) => this.error.set(errorMessage(e)),
    });
  }
}
