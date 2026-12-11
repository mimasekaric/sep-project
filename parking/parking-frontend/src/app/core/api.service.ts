import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { Order, OrderCreated, Quote, Session, Vehicle, Zone } from './models';

/** Calls to parking-service (through parking-gateway). The login token is added by authInterceptor. */
@Injectable({ providedIn: 'root' })
export class ParkingApi {
  private readonly http = inject(HttpClient);

  zones(): Observable<Zone[]> {
    return this.http.get<Zone[]>('/api/parking/zones');
  }

  vehicles(): Observable<Vehicle[]> {
    return this.http.get<Vehicle[]>('/api/parking/vehicles');
  }

  addVehicle(licensePlate: string): Observable<Vehicle> {
    return this.http.post<Vehicle>('/api/parking/vehicles', { licensePlate });
  }

  deleteVehicle(id: number): Observable<void> {
    return this.http.delete<void>(`/api/parking/vehicles/${id}`);
  }

  quote(zoneId: number, durationMinutes: number): Observable<Quote> {
    return this.http.get<Quote>('/api/parking/quote', { params: { zoneId, durationMinutes } });
  }

  /** The price is NOT sent - the server calculates it again. */
  startParking(zoneId: number, vehicleId: number, durationMinutes: number): Observable<OrderCreated> {
    return this.http.post<OrderCreated>('/api/parking/orders', { zoneId, vehicleId, durationMinutes });
  }

  orders(): Observable<Order[]> {
    return this.http.get<Order[]>('/api/parking/orders');
  }

  order(merchantOrderId: string): Observable<Order> {
    return this.http.get<Order>(`/api/parking/orders/${encodeURIComponent(merchantOrderId)}`);
  }

  activeSessions(): Observable<Session[]> {
    return this.http.get<Session[]>('/api/parking/sessions/active');
  }

  sessions(): Observable<Session[]> {
    return this.http.get<Session[]>('/api/parking/sessions');
  }
}

/** Readable message from an RFC 9457 problem response (our backend error format). */
export function errorMessage(error: unknown): string {
  if (error instanceof HttpErrorResponse) {
    const body = error.error as { detail?: string; errors?: Record<string, string> } | null;
    if (body?.errors) {
      return Object.entries(body.errors)
        .map(([field, message]) => `${field}: ${message}`)
        .join('; ');
    }
    if (body?.detail) return body.detail;
    if (error.status === 0) return 'The server is not reachable. Try again in a moment.';
  }
  return 'Something went wrong. Try again.';
}
