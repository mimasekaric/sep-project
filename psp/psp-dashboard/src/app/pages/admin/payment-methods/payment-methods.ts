import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';

import { AdminApi, errorMessage } from '../../../core/api.service';
import { PaymentMethodView } from '../../../core/models';

@Component({
  selector: 'app-payment-methods',
  imports: [ReactiveFormsModule],
  template: `
    <h1>Payment methods</h1>
    <p class="muted">
      Every payment method is a PSP plug-in. A new plug-in registers in Eureka with its
      <code>payment-method</code> code; once the code is added here, merchants can choose it right away,
      without restarting the PSP.
    </p>

    @if (error(); as message) {
      <p class="alert error" role="alert">{{ message }}</p>
    }

    <section class="card">
      <ul class="method-codes">
        @for (method of methods(); track method.id) {
          <li><code class="chip">{{ method.code }}</code></li>
        }
      </ul>
    </section>

    <section class="card">
      <h2>Add payment method</h2>
      <form class="inline-form" [formGroup]="form" (ngSubmit)="add()">
        <label class="field grow">
          <span>Code</span>
          <input formControlName="code" placeholder="PAYONEER" (input)="uppercase()" />
          @if (form.controls.code.touched && form.controls.code.invalid) {
            <small class="field-error">2–30 capital letters, digits or '_', starting with a letter</small>
          }
        </label>
        <button type="submit" class="button" [disabled]="form.invalid || busy()">Add</button>
      </form>
    </section>
  `,
})
export class PaymentMethodsPage {
  private readonly api = inject(AdminApi);
  protected readonly methods = signal<PaymentMethodView[]>([]);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly form = inject(FormBuilder).nonNullable.group({
    code: ['', [Validators.required, Validators.pattern(/^[A-Z][A-Z0-9_]{1,29}$/)]],
  });

  constructor() {
    this.api.paymentMethods().subscribe({
      next: (methods) => this.methods.set(methods),
      error: (e) => this.error.set(errorMessage(e)),
    });
  }

  protected uppercase(): void {
    const control = this.form.controls.code;
    control.setValue(control.value.toUpperCase(), { emitEvent: false });
  }

  protected add(): void {
    this.busy.set(true);
    this.error.set(null);
    this.api.addPaymentMethod(this.form.getRawValue().code).subscribe({
      next: (method) => {
        this.methods.set([...this.methods(), method].sort((a, b) => a.code.localeCompare(b.code)));
        this.form.reset();
        this.busy.set(false);
      },
      error: (e) => {
        this.error.set(errorMessage(e));
        this.busy.set(false);
      },
    });
  }
}
