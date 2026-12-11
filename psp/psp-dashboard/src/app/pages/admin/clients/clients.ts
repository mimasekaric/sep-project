import { Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';

import { AdminApi, errorMessage } from '../../../core/api.service';
import { ClientSummary } from '../../../core/models';

@Component({
  selector: 'app-clients',
  imports: [RouterLink],
  template: `
    <div class="page-head">
      <div>
        <h1>Clients</h1>
        <p class="muted">Systems that take payments through the PSP, with their merchants.</p>
      </div>
      <a class="button" routerLink="/admin/clients/new">Register client</a>
    </div>

    @if (error(); as message) {
      <p class="alert error" role="alert">{{ message }}</p>
    }

    @if (clients(); as list) {
      @if (list.length === 0) {
        <p class="empty card">No clients yet.</p>
      } @else {
        <div class="card table-card">
          <table>
            <thead>
              <tr>
                <th>Client</th>
                <th>Merchants (MERCHANT_ID)</th>
                <th>Administrators</th>
              </tr>
            </thead>
            <tbody>
              @for (client of list; track client.id) {
                <tr>
                  <td><a [routerLink]="['/admin/clients', client.id]">{{ client.name }}</a></td>
                  <td>
                    @for (id of client.merchantIds; track id) {
                      <code class="chip">{{ id }}</code>
                    }
                  </td>
                  <td class="muted">{{ client.usernames.join(', ') || '—' }}</td>
                </tr>
              }
            </tbody>
          </table>
        </div>
      }
    } @else if (!error()) {
      <p class="muted">Loading…</p>
    }
  `,
})
export class ClientsPage {
  protected readonly clients = signal<ClientSummary[] | null>(null);
  protected readonly error = signal<string | null>(null);

  constructor() {
    inject(AdminApi).clients().subscribe({
      next: (clients) => this.clients.set(clients),
      error: (e) => this.error.set(errorMessage(e)),
    });
  }
}
