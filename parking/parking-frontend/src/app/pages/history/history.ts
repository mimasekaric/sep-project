import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';

import { ParkingApi, errorMessage } from '../../core/api.service';
import { Order, Session } from '../../core/models';

@Component({
  selector: 'app-history',
  imports: [DatePipe, DecimalPipe],
  template: `
    <h1>History</h1>

    <h2>Parking</h2>
    <table>
      <tr><th>Vehicle</th><th>Zone</th><th>Start</th><th>End</th><th></th></tr>
      @for (s of sessions(); track s.id) {
        <tr>
          <td>{{ s.licensePlate }}</td>
          <td>{{ s.zoneName }}</td>
          <td>{{ s.startTime | date: 'd.M.y HH:mm' }}</td>
          <td>{{ s.endTime | date: 'd.M.y HH:mm' }}</td>
          <td>{{ s.active ? 'active' : 'finished' }}</td>
        </tr>
      } @empty {
        <tr><td colspan="5">No parking yet.</td></tr>
      }
    </table>

    <h2>Payments</h2>
    <table>
      <tr><th>Date</th><th>Vehicle</th><th>Zone</th><th>Minutes</th><th>Amount</th><th>Status</th></tr>
      @for (o of orders(); track o.id) {
        <tr>
          <td>{{ o.createdAt | date: 'd.M.y HH:mm' }}</td>
          <td>{{ o.licensePlate }}</td>
          <td>{{ o.zoneName }}</td>
          <td>{{ o.durationMinutes }}</td>
          <td>{{ o.amount | number: '1.2-2' }} {{ o.currency }}</td>
          <td>{{ o.status }}</td>
        </tr>
      } @empty {
        <tr><td colspan="6">No payments yet.</td></tr>
      }
    </table>
    @if (error()) {
      <p class="error">{{ error() }}</p>
    }
  `,
})
export class HistoryPage implements OnInit {
  private readonly api = inject(ParkingApi);

  protected readonly sessions = signal<Session[]>([]);
  protected readonly orders = signal<Order[]>([]);
  protected readonly error = signal('');

  ngOnInit(): void {
    this.api.sessions().subscribe({
      next: (sessions) => this.sessions.set(sessions),
      error: (e) => this.error.set(errorMessage(e)),
    });
    this.api.orders().subscribe({
      next: (orders) => this.orders.set(orders),
      error: (e) => this.error.set(errorMessage(e)),
    });
  }
}
