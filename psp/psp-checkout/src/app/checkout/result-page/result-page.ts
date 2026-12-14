import { HttpErrorResponse } from '@angular/common/http';
import { Component, DestroyRef, inject, signal } from '@angular/core';
import { ActivatedRoute } from '@angular/router';

import { CheckoutApi } from '../checkout-api';


@Component({
  selector: 'app-result-page',
  templateUrl: './result-page.html',
  styleUrl: './result-page.scss',
})
export class ResultPage {
  private static readonly POLL_MS = 2000;
  private static readonly MAX_ATTEMPTS = 15; // 15 x 2 s = 30 s

  private readonly api = inject(CheckoutApi);
  private readonly paymentId = inject(ActivatedRoute).snapshot.paramMap.get('paymentId') ?? '';
  private timer?: ReturnType<typeof setTimeout>;
  private attempts = 0;

  protected readonly message = signal('Processing your payment…');
  protected readonly waiting = signal(true);
  protected readonly failed = signal(false);

  constructor() {

    inject(DestroyRef).onDestroy(() => clearTimeout(this.timer));
    this.check();
  }

  private check(): void {
    this.attempts++;
    this.api.getResult(this.paymentId).subscribe({
      next: (res) => {
        if (res.redirectUrl) {
          this.message.set(
            res.status === 'SUCCESS'
              ? 'Payment successful. Taking you back to the merchant…'
              : 'Payment failed. Taking you back to the merchant…',
          );
          window.location.href = res.redirectUrl;
        } else if (this.attempts < ResultPage.MAX_ATTEMPTS) {
          this.timer = setTimeout(() => this.check(), ResultPage.POLL_MS);
        } else {
          this.waiting.set(false);
          this.message.set(
            'Your payment is still being processed. The merchant will be notified as soon as the bank finishes. Please do not pay again.',
          );
        }
      },
      error: (err: HttpErrorResponse) => {
        this.waiting.set(false);
        this.failed.set(true);
        this.message.set(
          err.status === 404 ? 'This payment does not exist.' : 'Something went wrong. Please return to the merchant app.',
        );
      },
    });
  }
}