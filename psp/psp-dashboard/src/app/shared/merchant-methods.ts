import { Component, computed, effect, input, output, signal, untracked } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { FieldState, MerchantView, MethodState } from '../core/models';

export interface MethodToggle {
  code: string;
  active: boolean;
}

export interface MethodConfigChange {
  code: string;
  /** field key -> value; an empty secret keeps the stored value */
  values: Record<string, string>;
}

/**
 * Payment methods of one merchant: every method of the PSP with an on/off switch, and the settings
 * (fields defined per method by the super admin) of the subscribed ones.
 * The last active method cannot be switched off (spec); the server checks this too.
 * Secret values are never sent to the browser: the input stays empty and an empty value keeps the stored one.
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
              @if (method.subscribed && !method.configured) {
                <span class="badge badge-warning" title="A required setting is empty: customers cannot pay with it yet">
                  Settings incomplete
                </span>
              }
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

          @if (method.subscribed && method.fields.length > 0) {
            @if (editing() === method.code) {
              <form class="settings-form" (ngSubmit)="saveConfig(method)">
                @for (field of method.fields; track field.key) {
                  <label class="settings-label" [for]="inputId(method, field)">
                    {{ field.label }}@if (field.required) {<span class="required" aria-hidden="true"> *</span>}
                  </label>
                  <div class="settings-input">
                    <input
                      [id]="inputId(method, field)"
                      [type]="field.secret ? 'password' : 'text'"
                      [value]="draft()[field.key] ?? ''"
                      (input)="setValue(field.key, $any($event.target).value)"
                      [class.invalid]="isMissing(field)"
                      [attr.aria-invalid]="isMissing(field)"
                      [attr.aria-describedby]="isMissing(field) ? inputId(method, field) + '-error' : null"
                      [attr.aria-required]="field.required"
                      maxlength="500"
                      autocomplete="off"
                      [placeholder]="field.secret && field.hasValue ? 'Saved — leave empty to keep it' : ''"
                    />
                    @if (isMissing(field)) {
                      <small class="field-error" [id]="inputId(method, field) + '-error'">Required</small>
                    }
                  </div>
                }
                <div class="settings-actions">
                  <button
                    type="submit"
                    class="button small"
                    [disabled]="busy() || !canSave(method)"
                    [title]="canSave(method) ? '' : 'Fill in the required settings first'"
                  >
                    Save
                  </button>
                  <button type="button" class="button ghost small" (click)="editing.set(null)">Cancel</button>
                </div>
              </form>
            } @else {
              <div class="config-view">
                <dl class="settings">
                  @for (field of method.fields; track field.key) {
                    <dt>{{ field.label }}</dt>
                    <dd>
                      @if (!field.hasValue) {
                        <span [class.missing]="field.required">{{ field.required ? 'Not set (required)' : 'Not set' }}</span>
                      } @else if (field.secret) {
                        <span class="muted">•••••• (saved)</span>
                      } @else {
                        <code>{{ field.value }}</code>
                      }
                    </dd>
                  }
                </dl>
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
  readonly toggled = output<MethodToggle>();
  readonly configChanged = output<MethodConfigChange>();

  protected readonly editing = signal<string | null>(null);
  /** Values typed in the open form: field key -> value */
  protected readonly draft = signal<Partial<Record<string, string>>>({});
  protected readonly activeCount = computed(
    () => this.merchant().paymentMethods.filter((m) => m.active).length,
  );

  constructor() {
    // The form stays open until the server answers: a saved change comes back as a new merchant and closes it,
    // an error leaves it open with what was typed.
    effect(() => {
      this.merchant();
      untracked(() => this.editing.set(null));
    });
  }

  protected isLastActive(method: MethodState): boolean {
    return method.active && this.activeCount() === 1;
  }

  /** The switch shows the server state: it changes only when the updated merchant comes back. */
  protected toggle(event: Event, method: MethodState): void {
    (event.target as HTMLInputElement).checked = method.active;
    this.toggled.emit({ code: method.code, active: !method.active });
  }

  protected startEdit(method: MethodState): void {
    this.draft.set(Object.fromEntries(method.fields.map((f) => [f.key, f.secret ? '' : (f.value ?? '')])));
    this.editing.set(method.code);
  }

  protected setValue(key: string, value: string): void {
    this.draft.update((draft) => ({ ...draft, [key]: value }));
  }

  /** A required setting left empty; a saved secret may stay empty (it is kept). Same rule as the server. */
  protected isMissing(field: FieldState): boolean {
    if (!field.required || (field.secret && field.hasValue)) return false;
    return !(this.draft()[field.key] ?? '').trim();
  }

  protected canSave(method: MethodState): boolean {
    return method.fields.every((f) => !this.isMissing(f));
  }

  protected inputId(method: MethodState, field: FieldState): string {
    return `setting-${this.merchant().merchantId}-${method.code}-${field.key}`;
  }

  protected saveConfig(method: MethodState): void {
    if (!this.canSave(method)) return;
    const values = Object.fromEntries(method.fields.map((f) => [f.key, this.draft()[f.key] ?? '']));
    this.configChanged.emit({ code: method.code, values });
  }
}
