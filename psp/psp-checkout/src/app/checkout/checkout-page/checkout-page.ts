import { DatePipe, DecimalPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { ActivatedRoute } from '@angular/router';

import { CheckoutApi, CheckoutData } from '../checkout-api';


@Component({
  selector: 'app-checkout-page',
  imports: [DecimalPipe, DatePipe],
  templateUrl: './checkout-page.html',
  styleUrl: './checkout-page.scss',
})
export class CheckoutPage {
  private readonly api = inject(CheckoutApi);
  private readonly transactionId = inject(ActivatedRoute).snapshot.paramMap.get('id') ?? '';

  protected readonly checkout = signal<CheckoutData | null>(null);
  protected readonly error = signal<string | null>(null);

  protected readonly busy = signal(false);

  protected readonly methodLabels: Record<string, string> = {
    CARD: 'Payment card',
    QR: 'IPS QR code',
    PAYPAL: 'PayPal',
    CRYPTO: 'Cryptocurrency',
  };

  constructor() {
    this.api.getCheckout(this.transactionId).subscribe({
      next: (data) => this.checkout.set(data),
      error: (err: HttpErrorResponse) => this.error.set(this.messageOf(err)),
    });
  }

  protected canPay(c: CheckoutData): boolean {
    return (c.status === 'CREATED' || c.status === 'PENDING') && c.paymentMethods.length > 0;
  }

  protected choose(method: string): void {
    if (this.busy()) {
      return;
    }
    this.busy.set(true);
    this.error.set(null);
    this.api.chooseMethod(this.transactionId, method).subscribe({
 
      next: (res) => (window.location.href = res.redirectUrl),
      error: (err: HttpErrorResponse) => {
        this.error.set(this.messageOf(err));
        this.busy.set(false);
      },
    });
  }

  protected statusMessage(status: string): string {
    switch (status) {
      case 'SUCCESS':
        return 'This transaction has already been paid.';
      case 'EXPIRED':
        return 'The time for payment has expired. Please return to the merchant app and try again.';
      default:
        return 'Payment is not possible. Please return to the merchant app.';
    }
  }

 
  private messageOf(err: HttpErrorResponse): string {
    switch (err.error?.code) {
      case 'TRANSACTION_NOT_FOUND':
      case 'INVALID_PARAMETER':
        return 'This transaction does not exist.';
      case 'TRANSACTION_EXPIRED':
        return 'The time for payment has expired.';
      case 'TRANSACTION_NOT_PAYABLE':
        return 'This transaction has already been completed.';
      case 'METHOD_ALREADY_CHOSEN':
        return 'Another payment method has already been chosen for this transaction.';
      case 'PAYMENT_METHOD_UNAVAILABLE':
        return 'This payment method is not available right now. Please try again in a few moments.';
      default:
        return 'Something went wrong. Please try again.';
    }
  }
}