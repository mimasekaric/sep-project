import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

/** GET /api/checkout/{id} (format B). The amount comes from the PSP, never from the URL. */
export interface CheckoutData {
  transactionId: string;
  merchantName: string;
  amount: number;
  currency: string;
  status: string;
  expiresAt: string;
  paymentMethods: string[];
}

export interface ChooseMethodResponse {
  redirectUrl: string;
}

export interface CheckoutResult {
  status: string;
  redirectUrl: string | null;
}

@Injectable({ providedIn: 'root' })
export class CheckoutApi {
  private readonly http = inject(HttpClient);

  getCheckout(transactionId: string): Observable<CheckoutData> {
    return this.http.get<CheckoutData>(`/api/checkout/${transactionId}`);
  }

  chooseMethod(transactionId: string, method: string): Observable<ChooseMethodResponse> {
    return this.http.post<ChooseMethodResponse>(`/api/checkout/${transactionId}/method`, { method });
  }
  
  getResult(paymentId: string): Observable<CheckoutResult> {
    return this.http.get<CheckoutResult>(`/api/checkout/result/${paymentId}`);
  }
}