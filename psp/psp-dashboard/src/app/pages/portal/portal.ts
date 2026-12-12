import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Observable } from 'rxjs';

import { PortalApi, errorMessage } from '../../core/api.service';
import { ClientOverview, MerchantView } from '../../core/models';
import { MerchantMethods, MethodConfigChange, MethodToggle } from '../../shared/merchant-methods';

const HTTPS_URL = /^https:\/\/[^\s/?#]+\S*$/;

@Component({
  selector: 'app-portal',
  imports: [ReactiveFormsModule, MerchantMethods],
  template: `
    @if (overview(); as client) {
      <h1>{{ client.name }}</h1>
      <p class="muted">
        Choose the payment methods your buyers can use. At least one method must stay active.
      </p>

      @if (error(); as message) {
        <p class="alert error" role="alert">{{ message }}</p>
      }
      @if (saved()) {
        <p class="alert success" role="status">Saved.</p>
      }

      @for (merchant of client.merchants; track merchant.merchantId) {
        <section class="card">
          <div class="merchant-head">
            <h2>{{ merchant.name }}</h2>
            <span class="muted">MERCHANT_ID</span>
            <code class="chip">{{ merchant.merchantId }}</code>
          </div>
          <app-merchant-methods
            [merchant]="merchant"
            [busy]="busy()"
            (toggled)="setActive(merchant, $event)"
            (configChanged)="setConfig(merchant, $event)"
          />
        </section>
      }

      <section class="card">
        <h2>URLs</h2>
        <p class="muted">
          The PSP sends payment status notifications to the webhook URL and returns buyers to the other three.
        </p>
        <form class="form-grid" [formGroup]="urls" (ngSubmit)="saveUrls()">
          @for (field of urlFields; track field.key) {
            <label class="field">
              <span>{{ field.label }}</span>
              <input [formControlName]="field.key" />
              @if (urls.controls[field.key].touched && urls.controls[field.key].invalid) {
                <small class="field-error">Must be an https:// URL</small>
              }
            </label>
          }
          <div class="actions">
            <button type="submit" class="button" [disabled]="urls.invalid || urls.pristine || busy()">Save URLs</button>
          </div>
        </form>
      </section>
    } @else if (error(); as message) {
      <p class="alert error" role="alert">{{ message }}</p>
    } @else {
      <p class="muted">Loading…</p>
    }
  `,
})
export class PortalPage {
  private readonly api = inject(PortalApi);
  protected readonly overview = signal<ClientOverview | null>(null);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly saved = signal(false);

  protected readonly urlFields = [
    { key: 'webhookUrl', label: 'Webhook URL (status notifications)' },
    { key: 'successUrl', label: 'Success URL' },
    { key: 'failedUrl', label: 'Failed URL' },
    { key: 'errorUrl', label: 'Error URL' },
  ] as const;

  protected readonly urls = inject(FormBuilder).nonNullable.group({
    webhookUrl: ['', [Validators.required, Validators.pattern(HTTPS_URL)]],
    successUrl: ['', [Validators.required, Validators.pattern(HTTPS_URL)]],
    failedUrl: ['', [Validators.required, Validators.pattern(HTTPS_URL)]],
    errorUrl: ['', [Validators.required, Validators.pattern(HTTPS_URL)]],
  });

  constructor() {
    this.api.overview().subscribe({
      next: (overview) => this.show(overview),
      error: (e) => this.error.set(errorMessage(e)),
    });
  }

  protected setActive(merchant: MerchantView, change: MethodToggle): void {
    this.updateMerchant(this.api.setMethodActive(merchant.merchantId, change.code, change.active));
  }

  protected setConfig(merchant: MerchantView, change: MethodConfigChange): void {
    this.updateMerchant(this.api.setMethodConfig(merchant.merchantId, change.code, change.values));
  }

  private updateMerchant(request: Observable<MerchantView>): void {
    this.busy.set(true);
    this.error.set(null);
    this.saved.set(false);
    request.subscribe({
      next: (updated) => {
        const overview = this.overview()!;
        this.overview.set({
          ...overview,
          merchants: overview.merchants.map((m) => (m.merchantId === updated.merchantId ? updated : m)),
        });
        this.busy.set(false);
      },
      error: (e) => {
        this.error.set(errorMessage(e));
        this.busy.set(false);
      },
    });
  }

  protected saveUrls(): void {
    this.busy.set(true);
    this.error.set(null);
    this.saved.set(false);
    this.api.updateUrls(this.urls.getRawValue()).subscribe({
      next: (overview) => {
        this.show(overview);
        this.saved.set(true);
        this.busy.set(false);
      },
      error: (e) => {
        this.error.set(errorMessage(e));
        this.busy.set(false);
      },
    });
  }

  private show(overview: ClientOverview): void {
    this.overview.set(overview);
    const { webhookUrl, successUrl, failedUrl, errorUrl } = overview;
    this.urls.reset({ webhookUrl, successUrl, failedUrl, errorUrl });
  }
}
