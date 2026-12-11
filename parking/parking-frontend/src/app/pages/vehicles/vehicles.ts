import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { ParkingApi, errorMessage } from '../../core/api.service';
import { Vehicle } from '../../core/models';

@Component({
  selector: 'app-vehicles',
  imports: [FormsModule],
  template: `
    <h1>My vehicles</h1>
    <table>
      <tr><th>License plate</th><th></th></tr>
      @for (v of vehicles(); track v.id) {
        <tr>
          <td>{{ v.licensePlate }}</td>
          <td><button type="button" (click)="remove(v)">Delete</button></td>
        </tr>
      } @empty {
        <tr><td colspan="2">No vehicles yet.</td></tr>
      }
    </table>

    <form (ngSubmit)="add()">
      <label>License plate <input name="plate" [(ngModel)]="plate" placeholder="BG 123-AB" required /></label>
      <button type="submit">Add vehicle</button>
    </form>
    @if (error()) {
      <p class="error">{{ error() }}</p>
    }
  `,
})
export class VehiclesPage implements OnInit {
  private readonly api = inject(ParkingApi);

  protected readonly vehicles = signal<Vehicle[]>([]);
  protected readonly error = signal('');
  protected plate = '';

  ngOnInit(): void {
    this.load();
  }

  add(): void {
    this.error.set('');
    this.api.addVehicle(this.plate).subscribe({
      next: () => {
        this.plate = '';
        this.load();
      },
      error: (e) => this.error.set(errorMessage(e)),
    });
  }

  /** The server refuses (409) to delete a vehicle that has parking history. */
  remove(vehicle: Vehicle): void {
    if (!confirm(`Delete ${vehicle.licensePlate}?`)) return;
    this.error.set('');
    this.api.deleteVehicle(vehicle.id).subscribe({
      next: () => this.load(),
      error: (e) => this.error.set(errorMessage(e)),
    });
  }

  private load(): void {
    this.api.vehicles().subscribe({
      next: (vehicles) => this.vehicles.set(vehicles),
      error: (e) => this.error.set(errorMessage(e)),
    });
  }
}
