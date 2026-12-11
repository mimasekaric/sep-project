import { HttpErrorResponse } from '@angular/common/http';
import { Component, DestroyRef, inject, signal } from '@angular/core';
import { ActivatedRoute } from '@angular/router';

import { CheckoutApi } from '../checkout-api';

/** The buyer is back from the bank (sequence 1, steps 12-13): wait for the final status, then go to the merchant. */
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

  protected readonly message = signal('Obrađujemo plaćanje…');
  protected readonly waiting = signal(true);
  protected readonly failed = signal(false);

  constructor() {
    // leaving the page stops the waiting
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
              ? 'Plaćanje je uspješno. Vraćamo vas prodavcu…'
              : 'Plaćanje nije uspjelo. Vraćamo vas prodavcu…',
          );
          window.location.href = res.redirectUrl;
        } else if (this.attempts < ResultPage.MAX_ATTEMPTS) {
          this.timer = setTimeout(() => this.check(), ResultPage.POLL_MS);
        } else {
          this.waiting.set(false);
          this.message.set(
            'Plaćanje se još obrađuje. Prodavac će dobiti potvrdu čim banka završi, nemojte plaćati ponovo.',
          );
        }
      },
      error: (err: HttpErrorResponse) => {
        this.waiting.set(false);
        this.failed.set(true);
        this.message.set(
          err.status === 404 ? 'Plaćanje ne postoji.' : 'Došlo je do greške. Vratite se u aplikaciju prodavca.',
        );
      },
    });
  }
}