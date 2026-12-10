import { DatePipe, DecimalPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { ActivatedRoute } from '@angular/router';

import { CheckoutApi, CheckoutData } from '../checkout-api';

/** PSP checkout page: the buyer sees the merchant and amount and chooses a payment method (sequence 1, step 5). */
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
  /** true after the first click: one click = one request (spec case 4) */
  protected readonly busy = signal(false);

  protected readonly methodLabels: Record<string, string> = {
    CARD: 'Platna kartica',
    QR: 'IPS QR kod',
    PAYPAL: 'PayPal',
    CRYPTO: 'Kriptovaluta',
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
      // leave the PSP: the bank page (or another payment page) takes over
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
        return 'Ova transakcija je već plaćena.';
      case 'EXPIRED':
        return 'Vrijeme za plaćanje je isteklo. Vratite se u aplikaciju prodavca i pokušajte ponovo.';
      default:
        return 'Plaćanje nije moguće. Vratite se u aplikaciju prodavca.';
    }
  }

  /** User-friendly message from the backend error code (format J); never shows technical details. */
  private messageOf(err: HttpErrorResponse): string {
    switch (err.error?.code) {
      case 'TRANSACTION_NOT_FOUND':
      case 'INVALID_PARAMETER':
        return 'Transakcija ne postoji.';
      case 'TRANSACTION_EXPIRED':
        return 'Vrijeme za plaćanje je isteklo.';
      case 'TRANSACTION_NOT_PAYABLE':
        return 'Ova transakcija je već završena.';
      case 'METHOD_ALREADY_CHOSEN':
        return 'Za ovu transakciju je već izabran drugi način plaćanja.';
      case 'PAYMENT_METHOD_UNAVAILABLE':
        return 'Ovaj način plaćanja trenutno nije dostupan. Pokušajte ponovo za nekoliko trenutaka.';
      default:
        return 'Došlo je do greške. Pokušajte ponovo.';
    }
  }
}