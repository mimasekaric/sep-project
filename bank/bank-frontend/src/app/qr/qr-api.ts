import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

/** GET /api/payment/{paymentId}/qr: everything the QR page shows (sequence 2, steps 7-8). */
export interface QrPayment {
  paymentId: string;
  status: string;
  /** NBS IPS QR text, turned into the QR image */
  qrText: string;
  payeeName: string;
  payeeAccount: string;
  /** what the buyer pays: IPS works only in dinars */
  amountRsd: number;
  /** the order's own amount and currency, e.g. 3.00 EUR */
  amount: number;
  currency: string;
  expiresAt: string;
  /** PSP result page; set only when the payment is finished */
  returnUrl: string | null;
}

@Injectable({ providedIn: 'root' })
export class QrApi {
  private readonly http = inject(HttpClient);

  getQrPayment(paymentId: string): Observable<QrPayment> {
    return this.http.get<QrPayment>(`/api/payment/${paymentId}/qr`);
  }
}
