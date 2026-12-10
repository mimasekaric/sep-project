import { DatePipe } from '@angular/common';
import { Component, OnInit, inject, input, numberAttribute, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Observable } from 'rxjs';

import { AdminApi, errorMessage } from '../../../core/api.service';
import { ClientDetail, MerchantView, UserView } from '../../../core/models';
import { MerchantMethods, MethodConfigChange, MethodToggle } from '../../../shared/merchant-methods';
import { SecretField } from '../../../shared/secret-field';

interface Revealed {
  label: string;
  value: string;
}

@Component({
  selector: 'app-client-detail',
  imports: [DatePipe, FormsModule, RouterLink, MerchantMethods, SecretField],
  template: `
    <a class="back" routerLink="/admin/clients">← Clients</a>

    @if (error(); as message) {
      <p class="alert error" role="alert">{{ message }}</p>
    }

    @if (client(); as c) {
      <div class="page-head">
        <div>
          <h1>{{ c.name }}</h1>
          <p class="muted">Client #{{ c.id }}</p>
        </div>
        <button type="button" class="button ghost" [disabled]="busy()" (click)="rotateApiKey()">
          New API key
        </button>
      </div>

      @if (revealed(); as secret) {
        <section class="card">
          <p class="alert warning" role="status">
            Shown only now. Send it to the client over a secure channel. The previous value no longer works.
          </p>
          <app-secret-field [label]="secret.label" [value]="secret.value" />
          <div class="actions">
            <button type="button" class="button ghost small" (click)="revealed.set(null)">Done</button>
          </div>
        </section>
      }

      <section class="card">
        <h2>URLs</h2>
        <dl class="details">
          <dt>Webhook</dt><dd><code>{{ c.webhookUrl }}</code></dd>
          <dt>Success</dt><dd><code>{{ c.successUrl }}</code></dd>
          <dt>Failed</dt><dd><code>{{ c.failedUrl }}</code></dd>
          <dt>Error</dt><dd><code>{{ c.errorUrl }}</code></dd>
        </dl>
      </section>

      <h2 class="section-title">Merchants</h2>
      @for (merchant of c.merchants; track merchant.merchantId) {
        <section class="card">
          <div class="merchant-head">
            <h3>{{ merchant.name }}</h3>
            <code class="chip">{{ merchant.merchantId }}</code>
          </div>
          <app-merchant-methods
            [merchant]="merchant"
            [busy]="busy()"
            [editableConfig]="true"
            (toggled)="setActive(merchant, $event)"
            (configChanged)="setConfig(merchant, $event)"
          />
        </section>
      }

      <section class="card">
        <h3>Add merchant</h3>
        <p class="muted">A client can serve several merchants; each gets its own MERCHANT_ID.</p>
        <div class="inline-form">
          <label class="field grow">
            <span>Merchant name</span>
            <input [(ngModel)]="newMerchantName" name="newMerchantName" />
          </label>
          <div class="checks">
            @for (code of allMethods(); track code) {
              <label class="check">
                <input type="checkbox" [checked]="newMerchantMethods().has(code)" (change)="toggleNewMethod(code)" />
                {{ code }}
              </label>
            }
          </div>
          <button
            type="button"
            class="button"
            [disabled]="busy() || !newMerchantName.trim() || newMerchantMethods().size === 0"
            (click)="addMerchant()"
          >
            Add merchant
          </button>
        </div>
      </section>

      <h2 class="section-title">Administrators</h2>
      <section class="card table-card">
        <table>
          <thead>
            <tr><th>Username</th><th>Status</th><th>Two-step login</th><th></th></tr>
          </thead>
          <tbody>
            @for (user of c.users; track user.id) {
              <tr>
                <td>{{ user.username }}</td>
                <td>
                  @if (user.locked) {
                    <span class="badge badge-danger">Locked until {{ user.lockedUntil | date: 'short' }}</span>
                  } @else if (user.mustChangePassword) {
                    <span class="badge">Must change password</span>
                  } @else {
                    <span class="badge badge-on">Active</span>
                  }
                </td>
                <td>
                  @if (user.mfaEnabled) {
                    <span class="badge badge-on">On</span>
                  } @else {
                    <span class="badge">Set up at next login</span>
                  }
                </td>
                <td class="right">
                  <button type="button" class="button ghost small" [disabled]="busy()" (click)="resetPassword(user)">
                    Reset password
                  </button>
                  @if (user.mfaEnabled) {
                    <button type="button" class="button ghost small" [disabled]="busy()" (click)="resetMfa(user)">
                      Reset two-step login
                    </button>
                  }
                </td>
              </tr>
            }
          </tbody>
        </table>
      </section>
    } @else if (!error()) {
      <p class="muted">Loading…</p>
    }
  `,
})
export class ClientDetailPage implements OnInit {
  /** Route parameter :id */
  readonly id = input.required({ transform: numberAttribute });

  private readonly api = inject(AdminApi);
  protected readonly client = signal<ClientDetail | null>(null);
  protected readonly allMethods = signal<string[]>([]);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly revealed = signal<Revealed | null>(null);
  protected newMerchantName = '';
  protected readonly newMerchantMethods = signal<Set<string>>(new Set());

  ngOnInit(): void {
    this.load();
    this.api.paymentMethods().subscribe((methods) => this.allMethods.set(methods.map((m) => m.code)));
  }

  protected setActive(merchant: MerchantView, change: MethodToggle): void {
    this.run(this.api.setMethodActive(merchant.merchantId, change.code, change.active), (updated) =>
      this.replaceMerchant(updated),
    );
  }

  protected setConfig(merchant: MerchantView, change: MethodConfigChange): void {
    this.run(this.api.setMethodConfig(merchant.merchantId, change.code, change.config), (updated) =>
      this.replaceMerchant(updated),
    );
  }

  protected rotateApiKey(): void {
    if (!confirm('Create a new API key? The current key stops working immediately.')) return;
    this.run(this.api.rotateApiKey(this.id()), (result) =>
      this.revealed.set({ label: 'New API key', value: result.apiKey }),
    );
  }

  protected resetPassword(user: UserView): void {
    if (!confirm(`Reset the password of ${user.username}? They must set a new one at the next login.`)) return;
    this.run(this.api.resetPassword(user.id), (result) => {
      this.revealed.set({ label: `Temporary password of ${result.username}`, value: result.temporaryPassword });
      this.load();
    });
  }

  /** Lost or replaced phone: the user pairs a new Authenticator app at the next login. */
  protected resetMfa(user: UserView): void {
    if (!confirm(`Reset two-step login of ${user.username}? They must pair a new Authenticator app at the next login.`)) {
      return;
    }
    this.run(this.api.resetMfa(user.id), () => this.load());
  }

  protected toggleNewMethod(code: string): void {
    const next = new Set(this.newMerchantMethods());
    if (next.has(code)) {
      next.delete(code);
    } else {
      next.add(code);
    }
    this.newMerchantMethods.set(next);
  }

  protected addMerchant(): void {
    this.run(this.api.addMerchant(this.id(), this.newMerchantName.trim(), [...this.newMerchantMethods()]), () => {
      this.newMerchantName = '';
      this.newMerchantMethods.set(new Set());
      this.load();
    });
  }

  private load(): void {
    this.api.client(this.id()).subscribe({
      next: (client) => this.client.set(client),
      error: (e) => this.error.set(errorMessage(e)),
    });
  }

  private replaceMerchant(updated: MerchantView): void {
    const client = this.client();
    if (!client) return;
    this.client.set({
      ...client,
      merchants: client.merchants.map((m) => (m.merchantId === updated.merchantId ? updated : m)),
    });
  }

  private run<T>(request: Observable<T>, onSuccess: (value: T) => void): void {
    this.busy.set(true);
    this.error.set(null);
    request.subscribe({
      next: (value) => {
        onSuccess(value);
        this.busy.set(false);
      },
      error: (e) => {
        this.error.set(errorMessage(e));
        this.busy.set(false);
      },
    });
  }
}
