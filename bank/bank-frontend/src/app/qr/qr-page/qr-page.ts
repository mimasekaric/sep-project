import { DecimalPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnDestroy, computed, inject, signal } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import QRCode from 'qrcode';

import { QrApi, QrPayment } from '../qr-api';

/** How often the page asks the bank whether the code has been paid. */
const CHECK_EVERY_MS = 3000;

/**
 * Bank page with the IPS QR code (sequence 2, steps 8-9 and 16). The buyer scans the code with the mobile bank app.
 * The page asks the bank every few seconds; when the payment is finished (paid, declined or expired) it sends
 * the buyer back to the PSP, which then sends them to the merchant.
 */
@Component({
  selector: 'app-qr-page',
  imports: [DecimalPipe],
  templateUrl: './qr-page.html',
  styleUrl: './qr-page.scss',
})
export class QrPage implements OnDestroy {
  private readonly api = inject(QrApi);
  private readonly paymentId = inject(ActivatedRoute).snapshot.paramMap.get('paymentId') ?? '';

  protected readonly payment = signal<QrPayment | null>(null);
  /** the QR code as an image (data URL) */
  protected readonly qrImage = signal<string | null>(null);
  protected readonly error = signal<string | null>(null);

  private readonly now = signal(Date.now());
  private readonly timer = setInterval(() => this.now.set(Date.now()), 1000);
  private readonly checker = setInterval(() => this.load(), CHECK_EVERY_MS);

  protected readonly secondsLeft = computed(() => {
    const p = this.payment();
    return p ? Math.max(0, Math.floor((Date.parse(p.expiresAt) - this.now()) / 1000)) : 0;
  });

  constructor() {
    this.load();
  }

  ngOnDestroy(): void {
    clearInterval(this.timer);
    clearInterval(this.checker);
  }

  protected countdown(): string {
    const s = this.secondsLeft();
    return `${Math.floor(s / 60)}:${String(s % 60).padStart(2, '0')}`;
  }

  /** 265000100000000681 -> 265-0001000000006-81, the way account numbers are printed in Serbia */
  protected formatAccount(account: string): string {
    return `${account.slice(0, 3)}-${account.slice(3, 16)}-${account.slice(16)}`;
  }

  private load(): void {
    this.api.getQrPayment(this.paymentId).subscribe({
      next: (p) => this.show(p),
      error: (err: HttpErrorResponse) => {
        // a short network problem should not hide the code; only "no such payment" is final
        if (err.status === 404) {
          this.error.set('Plaćanje ne postoji.');
          clearInterval(this.checker);
        }
      },
    });
  }

  private show(p: QrPayment): void {
    if (this.qrImage() === null) {
      QRCode.toDataURL(p.qrText, { errorCorrectionLevel: 'M', width: 280, margin: 2 })
        .then((image) => this.qrImage.set(image))
        .catch(() => this.error.set('QR kod nije moguće prikazati.'));
    }
    this.payment.set(p);
    if (p.returnUrl) {
      // finished: stop asking and go back to the PSP (step 16)
      clearInterval(this.checker);
      setTimeout(() => (window.location.href = p.returnUrl!), 1500);
    }
  }
}
