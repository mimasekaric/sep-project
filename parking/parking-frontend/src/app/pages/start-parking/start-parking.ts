import { DatePipe, DecimalPipe, SlicePipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';

import { ParkingApi, errorMessage } from '../../core/api.service';
import { Quote, Vehicle, Zone } from '../../core/models';

@Component({
  selector: 'app-start-parking',
  imports: [FormsModule, RouterLink, DatePipe, DecimalPipe, SlicePipe],
  template: `
    <h1>Start parking</h1>

    <h2>Zones</h2>
    <table>
      <tr><th>Zone</th><th>Price list</th><th>Duration</th><th>Extensions</th></tr>
      @for (zone of zones(); track zone.id) {
        <tr>
          <td>{{ zone.name }}</td>
          <td>
            @for (t of zone.tariffs; track $index) {
              <div>{{ t.days }} {{ t.timeFrom | slice: 0 : 5 }}–{{ t.timeTo | slice: 0 : 5 }}:
                {{ t.pricePerHour | number: '1.2-2' }} {{ zone.currency }}/h</div>
            }
            <small>Outside these hours parking is free. Paid time left after the charging hours
              continues on the next charging day.</small>
          </td>
          <td>{{ zone.minDurationMinutes / 60 }}–{{ zone.maxDurationMinutes / 60 }} h</td>
          <td>{{ zone.maxExtensions === 0 ? 'not allowed' : 'up to ' + zone.maxExtensions }}</td>
        </tr>
      }
    </table>

    <h2>Your parking</h2>
    @if (vehicles().length === 0) {
      <p>You have no vehicles yet. <a routerLink="/vehicles">Add a vehicle</a> first.</p>
    } @else {
      <form (ngSubmit)="pay()">
        <label>Zone
          <select name="zone" [(ngModel)]="zoneId" (ngModelChange)="zoneChanged()" required>
            @for (zone of zones(); track zone.id) {
              <option [ngValue]="zone.id">{{ zone.name }}</option>
            }
          </select>
        </label>
        <label>Vehicle
          <select name="vehicle" [(ngModel)]="vehicleId" required>
            @for (v of vehicles(); track v.id) {
              <option [ngValue]="v.id">{{ v.licensePlate }}</option>
            }
          </select>
        </label>
        <label>Duration
          <select name="hours" [(ngModel)]="hours" (ngModelChange)="quote.set(null)" required>
            @for (h of hourOptions(); track h) {
              <option [ngValue]="h">{{ h }} h</option>
            }
          </select>
        </label>
        <button type="button" (click)="showPrice()">Show price</button>

        @if (quote(); as q) {
          <p class="price">
            Price: <strong>{{ q.amount | number: '1.2-2' }} {{ q.currency }}</strong>
            (if you start now: until {{ q.endTime | date: 'HH:mm, EEE d.M.y' }})
          </p>
          <p><small>Parking starts when the payment is confirmed.</small></p>
          <button type="submit" [disabled]="busy()">Pay</button>
        }
      </form>
    }
    @if (error()) {
      <p class="error">{{ error() }}</p>
    }
  `,
})
export class StartParkingPage implements OnInit {
  private readonly api = inject(ParkingApi);

  protected readonly zones = signal<Zone[]>([]);
  protected readonly vehicles = signal<Vehicle[]>([]);
  protected readonly quote = signal<Quote | null>(null);
  protected readonly error = signal('');
  protected readonly busy = signal(false);

  protected zoneId: number | null = null;
  protected vehicleId: number | null = null;
  protected hours = 1;

  ngOnInit(): void {
    this.api.zones().subscribe({
      next: (zones) => {
        this.zones.set(zones);
        this.zoneId = zones[0]?.id ?? null;
      },
      error: (e) => this.error.set(errorMessage(e)),
    });
    this.api.vehicles().subscribe({
      next: (vehicles) => {
        this.vehicles.set(vehicles);
        this.vehicleId = vehicles[0]?.id ?? null;
      },
      error: (e) => this.error.set(errorMessage(e)),
    });
  }

  /** Hours the user can choose in the selected zone (zone rules: min and max duration). */
  protected hourOptions(): number[] {
    const zone = this.zones().find((z) => z.id === this.zoneId);
    if (!zone) return [];
    const options: number[] = [];
    for (let h = zone.minDurationMinutes / 60; h <= zone.maxDurationMinutes / 60; h++) {
      options.push(h);
    }
    return options;
  }

  protected zoneChanged(): void {
    this.quote.set(null);
    this.hours = this.hourOptions()[0] ?? 1;
  }

  /** Price is calculated by the server (zone tariffs, current time). */
  showPrice(): void {
    if (this.zoneId === null) return;
    this.error.set('');
    this.api.quote(this.zoneId, this.hours * 60).subscribe({
      next: (quote) => this.quote.set(quote),
      error: (e) => {
        this.quote.set(null);
        this.error.set(errorMessage(e));
      },
    });
  }

  /** Creates the order and sends the browser to the PSP payment page. */
  pay(): void {
    if (this.zoneId === null || this.vehicleId === null) return;
    this.busy.set(true);
    this.error.set('');
    this.api.startParking(this.zoneId, this.vehicleId, this.hours * 60).subscribe({
      next: (order) => (window.location.href = order.paymentUrl),
      error: (e) => {
        this.error.set(errorMessage(e));
        this.busy.set(false);
      },
    });
  }
}
