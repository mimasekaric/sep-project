import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

/** GET /api/payment/{paymentId}: what the form shows (never card data). */
export interface PaymentFormData {
  paymentId: string;
  merchantName: string;
  amount: number;
  currency: string;
  status: string;
  expiresAt: string;
}

/** Card data sent ONLY to the bank (spec step 4): PAN, SECURITY_CODE, CARD_HOLDER_NAME, MM/YY. */
export interface CardPayment {
  pan: string;
  securityCode: string;
  cardHolderName: string;
  expiry: string;
}

/** Result of the payment and the PSP page the buyer returns to (step 7). */
export interface PaymentResult {
  status: string;
  returnUrl: string;
}

@Injectable({ providedIn: 'root' })
export class PaymentApi {
  private readonly http = inject(HttpClient);

  getPayment(paymentId: string): Observable<PaymentFormData> {
    return this.http.get<PaymentFormData>(`/api/payment/${paymentId}`);
  }

  pay(paymentId: string, card: CardPayment): Observable<PaymentResult> {
    return this.http.post<PaymentResult>(`/api/payment/${paymentId}`, card);
  }
}