import { Component, computed, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { MerchantView, MethodState } from '../core/models';

export interface MethodToggle {
  code: string;
  active: boolean;
}

export interface MethodConfigChange {
  code: string;
  config: string;
}

/**
 * Payment methods of one merchant: every method of the PSP with an on/off switch.
 * The last active method cannot be switched off (spec); the server checks this too.
 * With `editableConfig` (super admin) the settings of subscribed methods can be edited.
 */
@Component({
  selector: 'app-merchant-methods',
  imports: [FormsModule],
  template: `
    <ul class="methods">
      @for (method of merchant().paymentMethods; track method.code) {
        <li class="method" [class.on]="method.active">
          <div class="method-main">
            <div>
              <span class="method-code">{{ method.code }}</span>
              <span class="badge" [class.badge-on]="method.active">
                {{ method.active ? 'Active' : method.subscribed ? 'Inactive' : 'Not subscribed' }}
              </span>
            </div>
            <label
              class="switch"
              [title]="isLastActive(method) ? 'At least one payment method must stay active' : ''"
            >
              <input
                type="checkbox"
                role="switch"
                [checked]="method.active"
                [disabled]="busy() || isLastActive(method)"
                (change)="toggle($event, method)"
                [attr.aria-label]="(method.active ? 'Deactivate ' : 'Activate ') + method.code"
              />
              <span class="slider"></span>
            </label>
          </div>

          @if (editableConfig() && method.subscribed) {
            @if (editing() === method.code) {
              <div class="config-edit">
                <textarea
                  rows="3"
                  [(ngModel)]="draft"
                  [attr.aria-label]="method.code + ' settings (JSON)'"
                  placeholder='{"bankMerchantId": "ACQ-100001"}'
                ></textarea>
                <div class="actions">
                  <button type="button" class="button small" [disabled]="busy()" (click)="saveConfig(method.code)">
                    Save
                  </button>
                  <button type="button" class="button ghost small" (click)="editing.set(null)">Cancel</button>
                </div>
              </div>
            } @else {
              <div class="config-view">
                <code class="muted">{{ method.config ?? 'No settings' }}</code>
                <button type="button" class="link" (click)="startEdit(method)">Edit settings</button>
              </div>
            }
          }
        </li>
      }
    </ul>
    @if (activeCount() === 1) {
      <p class="hint">At least one payment method must stay active, so the last one cannot be switched off.</p>
    }
  `,
})
export class MerchantMethods {
  readonly merchant = input.required<MerchantView>();
  readonly busy = input(false);
  readonly editableConfig = input(false);
  readonly toggled = output<MethodToggle>();
  readonly configChanged = output<MethodConfigChange>();

  protected readonly editing = signal<string | null>(null);
  protected draft = '';
  protected readonly activeCount = computed(
    () => this.merchant().paymentMethods.filter((m) => m.active).length,
  );

  protected isLastActive(method: MethodState): boolean {
    return method.active && this.activeCount() === 1;
  }

  /** The switch shows the server state: it changes only when the updated merchant comes back. */
  protected toggle(event: Event, method: MethodState): void {
    (event.target as HTMLInputElement).checked = method.active;
    this.toggled.emit({ code: method.code, active: !method.active });
  }

  protected startEdit(method: MethodState): void {
    this.draft = method.config ?? '';
    this.editing.set(method.code);
  }

  protected saveConfig(code: string): void {
    this.configChanged.emit({ code, config: this.draft });
    this.editing.set(null);
  }
}
