import { Component, input, signal } from '@angular/core';

/** A one-time credential (API key, secret, temporary password) with a copy button. */
@Component({
  selector: 'app-secret-field',
  template: `
    <div class="secret">
      <span class="secret-label">{{ label() }}</span>
      <div class="secret-row">
        <code>{{ value() }}</code>
        <button type="button" class="button ghost small" (click)="copy()">
          {{ copied() ? 'Copied' : 'Copy' }}
        </button>
      </div>
    </div>
  `,
})
export class SecretField {
  readonly label = input.required<string>();
  readonly value = input.required<string>();
  protected readonly copied = signal(false);

  protected copy(): void {
    navigator.clipboard.writeText(this.value()).then(() => {
      this.copied.set(true);
      setTimeout(() => this.copied.set(false), 1500);
    });
  }
}
