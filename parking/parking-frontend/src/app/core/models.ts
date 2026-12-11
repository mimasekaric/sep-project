// Shapes of the JSON that parking-gateway returns (user-service + parking-service).
// Amounts are numbers in JSON (BigDecimal), times are ISO strings in UTC.

export interface TokenResponse {
  accessToken: string;
  tokenType: string;
  expiresIn: number; // seconds
}

export interface RegisterRequest {
  email: string;
  password: string;
  firstName: string;
  lastName: string;
}

export interface Tariff {
  days: string; // "MON-FRI" or "SAT"
  timeFrom: string; // "07:00:00"
  timeTo: string;
  pricePerHour: number;
}

export interface Zone {
  id: number;
  name: string;
  currency: string;
  minDurationMinutes: number;
  maxDurationMinutes: number;
  maxExtensions: number;
  tariffs: Tariff[];
}

export interface Vehicle {
  id: number;
  licensePlate: string;
}

export interface Quote {
  amount: number;
  currency: string;
  startTime: string;
  endTime: string;
}

export interface OrderCreated {
  merchantOrderId: string;
  amount: number;
  currency: string;
  paymentUrl: string;
}

export type OrderStatus = 'PENDING' | 'PAID' | 'FAILED' | 'CANCELLED' | 'ERROR' | 'REFUNDED';

export interface Order {
  id: number;
  merchantOrderId: string;
  zoneName: string;
  licensePlate: string;
  type: 'NEW' | 'EXTENSION';
  durationMinutes: number;
  amount: number;
  currency: string;
  status: OrderStatus;
  globalTransactionId: string | null;
  createdAt: string;
}

export interface Session {
  id: number;
  zoneName: string;
  licensePlate: string;
  startTime: string;
  endTime: string;
  status: string;
  active: boolean;
}
