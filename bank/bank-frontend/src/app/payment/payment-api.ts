import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

export interface PaymentFormData {
  paymentId: string;
  merchantName: string;
  amount: number;
  currency: string;
  status: string;
  expiresAt: string;
}


export interface CardPayment {
  pan: string;
  securityCode: string;
  cardHolderName: string;
  expiry: string;
}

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