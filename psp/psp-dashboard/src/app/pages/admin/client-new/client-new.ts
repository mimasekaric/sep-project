import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';

import { AdminApi, errorMessage } from '../../../core/api.service';
import { RegisterClientResponse } from '../../../core/models';
import { SecretField } from '../../../shared/secret-field';

const HTTPS_URL = /^https:\/\/[^\s/?#]+\S*$/;

@Component({
  selector: 'app-client-new',
  imports: [ReactiveFormsModule, RouterLink, SecretField],
  template: `
    <a class="back" routerLink="/admin/clients">← Clients</a>

    @if (created(); as result) {
      <section class="card">
        <h1>Client registered</h1>
        <p class="alert warning" role="status">
          Send these credentials to the client over a secure channel. They are shown <strong>only now</strong>:
          the PSP stores only hashes, so a lost API key or password can only be replaced with a new one.
        </p>
        <div class="secrets">
          <app-secret-field label="MERCHANT_ID" [value]="result.merchantId" />
          <app-secret-field label="API key" [value]="result.apiKey" />
          <app-secret-field label="Webhook signing secret (HMAC)" [value]="result.hmacSecret" />
          <app-secret-field label="Administrator username" [value]="result.adminUsername" />
          <app-secret-field label="Temporary password (must be changed at the first login)" [value]="result.temporaryPassword" />
        </div>
        <div class="actions">
          <a class="button" [routerLink]="['/admin/clients', result.clientId]">Open client</a>
          <a class="button ghost" routerLink="/admin/clients">Back to clients</a>
        </div>
      </section>
    } @else {
      <h1>Register client</h1>
      <p class="muted">
        Creates the client, its first merchant (with a new MERCHANT_ID) and the client's administrator account.
      </p>

      @if (error(); as message) {
        <p class="alert error" role="alert">{{ message }}</p>
      }

      <form class="card form-grid" [formGroup]="form" (ngSubmit)="submit()">
        <fieldset>
          <legend>Client</legend>
          <label class="field">
            <span>Client name</span>
            <input formControlName="name" placeholder="Online Parking" />
          </label>
          <label class="field">
            <span>First merchant name <small class="muted">(optional, defaults to the client name)</small></span>
            <input formControlName="merchantName" />
          </label>
          <label class="field">
            <span>Administrator username</span>
            <input formControlName="adminUsername" autocomplete="off" placeholder="parking-admin" />
            @if (invalid('adminUsername')) {
              <small class="field-error">3–100 letters, digits, '.', '_' or '-'</small>
            }
          </label>
        </fieldset>

        <fieldset>
          <legend>URLs agreed with the client (https only)</legend>
          @for (field of urlFields; track field.key) {
            <label class="field">
              <span>{{ field.label }}</span>
              <input [formControlName]="field.key" [placeholder]="field.placeholder" />
              @if (invalid(field.key)) {
                <small class="field-error">Must be an https:// URL</small>
              }
            </label>
          }
        </fieldset>

        <fieldset>
          <legend>Payment methods</legend>
          @if (methods().length === 0) {
            <p class="muted">Loading…</p>
          }
          <div class="checks">
            @for (code of methods(); track code) {
              <label class="check">
                <input type="checkbox" [checked]="selected().has(code)" (change)="toggle(code)" />
                {{ code }}
              </label>
            }
          </div>
          @if (selected().size === 0) {
            <small class="field-error">Choose at least one payment method</small>
          }
        </fieldset>

        <div class="actions">
          <button type="submit" class="button" [disabled]="form.invalid || selected().size === 0 || loading()">
            {{ loading() ? 'Registering…' : 'Register client' }}
          </button>
        </div>
      </form>
    }
  `,
})
export class ClientNewPage {
  private readonly api = inject(AdminApi);
  protected readonly methods = signal<string[]>([]);
  protected readonly selected = signal<Set<string>>(new Set());
  protected readonly loading = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly created = signal<RegisterClientResponse | null>(null);

  protected readonly urlFields = [
    { key: 'webhookUrl', label: 'Webhook URL (status notifications)', placeholder: 'https://shop.example.com/api/payments/webhook' },
    { key: 'successUrl', label: 'Success URL', placeholder: 'https://shop.example.com/payment/success' },
    { key: 'failedUrl', label: 'Failed URL', placeholder: 'https://shop.example.com/payment/failed' },
    { key: 'errorUrl', label: 'Error URL', placeholder: 'https://shop.example.com/payment/error' },
  ] as const;

  protected readonly form = inject(FormBuilder).nonNullable.group({
    name: ['', [Validators.required, Validators.maxLength(100)]],
    merchantName: ['', Validators.maxLength(100)],
    adminUsername: ['', [Validators.required, Validators.pattern(/^[a-zA-Z0-9._-]{3,100}$/)]],
    webhookUrl: ['', [Validators.required, Validators.pattern(HTTPS_URL)]],
    successUrl: ['', [Validators.required, Validators.pattern(HTTPS_URL)]],
    failedUrl: ['', [Validators.required, Validators.pattern(HTTPS_URL)]],
    errorUrl: ['', [Validators.required, Validators.pattern(HTTPS_URL)]],
  });

  constructor() {
    this.api.paymentMethods().subscribe({
      next: (methods) => this.methods.set(methods.map((m) => m.code)),
      error: (e) => this.error.set(errorMessage(e)),
    });
  }

  protected invalid(key: keyof typeof this.form.controls): boolean {
    const control = this.form.controls[key];
    return control.touched && control.invalid;
  }

  protected toggle(code: string): void {
    const next = new Set(this.selected());
    if (next.has(code)) {
      next.delete(code);
    } else {
      next.add(code);
    }
    this.selected.set(next);
  }

  protected submit(): void {
    this.loading.set(true);
    this.error.set(null);
    const value = this.form.getRawValue();
    this.api.registerClient({ ...value, paymentMethods: [...this.selected()] }).subscribe({
      next: (result) => this.created.set(result),
      error: (e) => {
        this.error.set(errorMessage(e));
        this.loading.set(false);
      },
    });
  }
}
