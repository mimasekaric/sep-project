import { DecimalPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnDestroy, computed, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';

import { CardBrand, cardBrand, digitsOnly, expiryValidator, panValidator } from '../card-validators';
import { PaymentApi, PaymentFormData } from '../payment-api';

/**
 * Bank payment form (spec step 4): card logos, Luhn, MM/YY, amount not editable,
 * limited in time and one attempt only. Card data is never stored in the browser.
 */
@Component({
  selector: 'app-payment-form',
  imports: [ReactiveFormsModule, DecimalPipe],
  templateUrl: './payment-form.html',
  styleUrl: './payment-form.scss',
})
export class PaymentForm implements OnDestroy {
  private readonly api = inject(PaymentApi);
  private readonly paymentId = inject(ActivatedRoute).snapshot.paramMap.get('paymentId') ?? '';

  protected readonly payment = signal<PaymentFormData | null>(null);
  protected readonly error = signal<string | null>(null);
  /** true after "Plati": one attempt per form (spec 4d) */
  protected readonly submitted = signal(false);
  protected readonly brand = signal<CardBrand>(null);

  private readonly now = signal(Date.now());
  private readonly timer = setInterval(() => this.now.set(Date.now()), 1000);

  protected readonly secondsLeft = computed(() => {
    const p = this.payment();
    return p ? Math.max(0, Math.floor((Date.parse(p.expiresAt) - this.now()) / 1000)) : 0;
  });
  protected readonly expired = computed(() => this.payment() !== null && this.secondsLeft() === 0);

  protected readonly form = inject(NonNullableFormBuilder).group({
    pan: ['', [Validators.required, panValidator]],
    cardHolderName: ['', [Validators.required, Validators.pattern(/^[\p{L}' -]{2,100}$/u)]],
    expiry: ['', [Validators.required, expiryValidator]],
    securityCode: ['', [Validators.required, Validators.pattern(/^\d{3}$/)]],
  });

  constructor() {
    this.form.controls.pan.valueChanges.subscribe((value) => this.brand.set(cardBrand(value)));
    this.api.getPayment(this.paymentId).subscribe({
      next: (p) => this.payment.set(p),
      error: (err: HttpErrorResponse) => this.error.set(this.messageOf(err)),
    });
  }

  ngOnDestroy(): void {
    clearInterval(this.timer);
  }

  /** Show a field's error only after the buyer has left the field (or pressed "Plati"). */
  protected showError(name: 'pan' | 'cardHolderName' | 'expiry' | 'securityCode'): boolean {
    const control = this.form.controls[name];
    return control.invalid && control.touched;
  }

  protected countdown(): string {
    const s = this.secondsLeft();
    return `${Math.floor(s / 60)}:${String(s % 60).padStart(2, '0')}`;
  }

  protected pay(): void {
    if (this.submitted() || this.expired()) {
      return;
    }
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.submitted.set(true);
    const v = this.form.getRawValue();
    const card = {
      pan: digitsOnly(v.pan),
      securityCode: v.securityCode,
      cardHolderName: v.cardHolderName.trim(),
      expiry: v.expiry,
    };
    // card data does not stay in the page after it is sent
    this.form.reset();
    this.form.disable();

    this.api.pay(this.paymentId, card).subscribe({
      next: (result) => (window.location.href = result.returnUrl),
      error: (err: HttpErrorResponse) => this.error.set(this.messageOf(err)),
    });
  }

  private messageOf(err: HttpErrorResponse): string {
    switch (err.error?.code) {
      case 'PAYMENT_NOT_FOUND':
        return 'Plaćanje ne postoji.';
      case 'PAYMENT_EXPIRED':
        return 'Vrijeme za plaćanje je isteklo.';
      case 'PAYMENT_ALREADY_PROCESSED':
        return 'Ovo plaćanje je već obrađeno.';
      default:
        return 'Plaćanje trenutno nije moguće. Vratite se u aplikaciju prodavca.';
    }
  }
}