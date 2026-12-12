import { Component, inject, signal } from '@angular/core';
import { AbstractControl, FormBuilder, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';

import { AdminApi, errorMessage } from '../../../core/api.service';
import { FieldDefinition, PaymentMethodView } from '../../../core/models';

const KEY_PATTERN = /^[a-zA-Z][a-zA-Z0-9_]{0,49}$/;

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

    @for (method of methods(); track method.id) {
      <section class="card collapsible" [class.open]="isOpen(method)">
        <button
          type="button"
          class="collapse-head"
          (click)="toggle(method)"
          [attr.aria-expanded]="isOpen(method)"
          [attr.aria-controls]="'method-' + method.code"
        >
          <span class="collapse-title">{{ method.code }}</span>
          <span class="muted">{{ method.fields.length }} {{ method.fields.length === 1 ? 'setting' : 'settings' }}</span>
          <svg class="chevron" viewBox="0 0 20 20" width="20" height="20" aria-hidden="true">
            <path d="M5 7.5 10 12.5 15 7.5" fill="none" stroke="currentColor" stroke-width="2"
                  stroke-linecap="round" stroke-linejoin="round" />
          </svg>
        </button>

        @if (isOpen(method)) {
          <div class="collapse-body" [id]="'method-' + method.code">
            <p class="hint">
              Settings every merchant fills in for {{ method.code }}. The plug-in reads them under their key;
              locked settings are used by the plug-in code and cannot be removed.
            </p>

            @if (method.fields.length > 0) {
              <div class="table-wrap">
                <table class="fields-table">
                  <thead>
                    <tr>
                      <th>Label</th>
                      <th>Key</th>
                      <th>Required</th>
                      <th>Secret</th>
                      <th class="right"><span class="visually-hidden">Actions</span></th>
                    </tr>
                  </thead>
                  <tbody>
                    @for (field of method.fields; track field.id) {
                      <tr>
                        <td>{{ field.label }}</td>
                        <td><code>{{ field.key }}</code></td>
                        <td>{{ field.required ? 'Yes' : '—' }}</td>
                        <td>
                          @if (field.secret) {
                            <span class="badge badge-warning">Secret</span>
                          } @else {
                            —
                          }
                        </td>
                        <td class="right">
                          @if (field.locked) {
                            <span class="badge" title="The {{ method.code }} plug-in reads this setting, so it cannot be removed">
                              Locked
                            </span>
                          } @else {
                            <button
                              type="button"
                              class="button ghost small"
                              [disabled]="busy()"
                              (click)="removeField(method, field)"
                            >
                              Remove
                            </button>
                          }
                        </td>
                      </tr>
                    }
                  </tbody>
                </table>
              </div>
            } @else {
              <p class="muted">No settings.</p>
            }

            @if (adding() === method.code) {
              <form class="settings-form" [formGroup]="fieldForm" (ngSubmit)="addField(method)">
                <label class="settings-label" [for]="'new-label-' + method.code">Label</label>
                <div class="settings-input">
                  <input
                    [id]="'new-label-' + method.code"
                    formControlName="label"
                    placeholder="Bank merchant ID"
                    [class.invalid]="showError('label')"
                    [attr.aria-invalid]="showError('label')"
                  />
                  @if (showError('label')) {
                    <small class="field-error">Required, at most 100 characters</small>
                  }
                </div>

                <label class="settings-label" [for]="'new-key-' + method.code">Key</label>
                <div class="settings-input">
                  <input
                    [id]="'new-key-' + method.code"
                    formControlName="key"
                    placeholder="bankMerchantId"
                    autocomplete="off"
                    [class.invalid]="showError('key')"
                    [attr.aria-invalid]="showError('key')"
                  />
                  @if (showError('key')) {
                    <small class="field-error">
                      @if (fieldForm.controls.key.hasError('taken')) {
                        {{ method.code }} already has this key
                      } @else {
                        1–50 letters, digits or '_', starting with a letter
                      }
                    </small>
                  }
                </div>

                <div class="settings-actions checks">
                  <label class="check"><input type="checkbox" formControlName="required" /> Required</label>
                  <label class="check">
                    <input type="checkbox" formControlName="secret" /> Secret (stored encrypted, never shown again)
                  </label>
                </div>
                <div class="settings-actions">
                  <button type="submit" class="button small" [disabled]="fieldForm.invalid || busy()">Add setting</button>
                  <button type="button" class="button ghost small" (click)="adding.set(null)">Cancel</button>
                </div>
              </form>
            } @else {
              <button type="button" class="link" (click)="startAdding(method)">+ Add setting</button>
            }
          </div>
        }
      </section>
    }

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
  private readonly fb = inject(FormBuilder).nonNullable;
  protected readonly methods = signal<PaymentMethodView[]>([]);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  /** Codes of the expanded method cards */
  protected readonly expanded = signal<ReadonlySet<string>>(new Set());
  /** Code of the method whose "add setting" form is open */
  protected readonly adding = signal<string | null>(null);
  protected readonly form = this.fb.group({
    code: ['', [Validators.required, Validators.pattern(/^[A-Z][A-Z0-9_]{1,29}$/)]],
  });
  protected readonly fieldForm = this.fb.group({
    label: ['', [Validators.required, Validators.maxLength(100)]],
    key: [''],
    required: [true],
    secret: [false],
  });

  constructor() {
    this.api.paymentMethods().subscribe({
      next: (methods) => this.methods.set(methods),
      error: (e) => this.error.set(errorMessage(e)),
    });
  }

  protected isOpen(method: PaymentMethodView): boolean {
    return this.expanded().has(method.code);
  }

  protected toggle(method: PaymentMethodView): void {
    const next = new Set(this.expanded());
    if (!next.delete(method.code)) next.add(method.code);
    this.expanded.set(next);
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
        this.expanded.set(new Set([...this.expanded(), method.code]));
        this.form.reset();
        this.busy.set(false);
      },
      error: (e) => {
        this.error.set(errorMessage(e));
        this.busy.set(false);
      },
    });
  }

  /** Red input once the user has typed in it or left it. */
  protected showError(name: 'label' | 'key'): boolean {
    const control = this.fieldForm.controls[name];
    return control.invalid && (control.dirty || control.touched);
  }

  protected startAdding(method: PaymentMethodView): void {
    const taken = new Set(method.fields.map((f) => f.key));
    const notTaken = (control: AbstractControl): ValidationErrors | null =>
      taken.has(control.value) ? { taken: true } : null;
    this.fieldForm.reset();
    this.fieldForm.controls.key.setValidators([Validators.required, Validators.pattern(KEY_PATTERN), notTaken]);
    this.fieldForm.controls.key.updateValueAndValidity();
    this.adding.set(method.code);
  }

  protected addField(method: PaymentMethodView): void {
    if (this.fieldForm.invalid) return;
    this.busy.set(true);
    this.error.set(null);
    this.api.addField(method.code, this.fieldForm.getRawValue()).subscribe({
      next: (updated) => {
        this.replace(updated);
        this.adding.set(null);
        this.busy.set(false);
      },
      error: (e) => {
        this.error.set(errorMessage(e));
        this.busy.set(false);
      },
    });
  }

  protected removeField(method: PaymentMethodView, field: FieldDefinition): void {
    if (!confirm(`Remove "${field.label}" from ${method.code}? The values merchants entered for it are deleted too.`)) {
      return;
    }
    this.busy.set(true);
    this.error.set(null);
    this.api.removeField(method.code, field.id).subscribe({
      next: (updated) => {
        this.replace(updated);
        this.busy.set(false);
      },
      error: (e) => {
        this.error.set(errorMessage(e));
        this.busy.set(false);
      },
    });
  }

  private replace(updated: PaymentMethodView): void {
    this.methods.set(this.methods().map((m) => (m.id === updated.id ? updated : m)));
  }
}
