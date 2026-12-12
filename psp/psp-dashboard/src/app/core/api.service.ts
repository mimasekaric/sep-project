import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import {
  AddFieldRequest,
  ApiKeyResponse,
  ClientDetail,
  ClientOverview,
  ClientSummary,
  ClientUrls,
  MerchantView,
  PaymentMethodView,
  RegisterClientRequest,
  RegisterClientResponse,
  TemporaryPasswordResponse,
} from './models';

/** Super admin API (/api/admin). */
@Injectable({ providedIn: 'root' })
export class AdminApi {
  private readonly http = inject(HttpClient);

  clients(): Observable<ClientSummary[]> {
    return this.http.get<ClientSummary[]>('/api/admin/clients');
  }

  client(id: number): Observable<ClientDetail> {
    return this.http.get<ClientDetail>(`/api/admin/clients/${id}`);
  }

  registerClient(request: RegisterClientRequest): Observable<RegisterClientResponse> {
    return this.http.post<RegisterClientResponse>('/api/admin/clients', request);
  }

  addMerchant(clientId: number, name: string, paymentMethods: string[]): Observable<MerchantView> {
    return this.http.post<MerchantView>(`/api/admin/clients/${clientId}/merchants`, { name, paymentMethods });
  }

  rotateApiKey(clientId: number): Observable<ApiKeyResponse> {
    return this.http.post<ApiKeyResponse>(`/api/admin/clients/${clientId}/api-key`, {});
  }

  resetPassword(userId: number): Observable<TemporaryPasswordResponse> {
    return this.http.post<TemporaryPasswordResponse>(`/api/admin/users/${userId}/reset-password`, {});
  }

  resetMfa(userId: number): Observable<void> {
    return this.http.post<void>(`/api/admin/users/${userId}/reset-mfa`, {});
  }

  setMethodActive(merchantId: string, code: string, active: boolean): Observable<MerchantView> {
    return this.http.put<MerchantView>(
      `/api/admin/merchants/${encodeURIComponent(merchantId)}/payment-methods/${encodeURIComponent(code)}`,
      { active },
    );
  }

  setMethodConfig(merchantId: string, code: string, values: Record<string, string>): Observable<MerchantView> {
    return this.http.put<MerchantView>(
      `/api/admin/merchants/${encodeURIComponent(merchantId)}/payment-methods/${encodeURIComponent(code)}/config`,
      { values },
    );
  }

  paymentMethods(): Observable<PaymentMethodView[]> {
    return this.http.get<PaymentMethodView[]>('/api/admin/payment-methods');
  }

  addPaymentMethod(code: string): Observable<PaymentMethodView> {
    return this.http.post<PaymentMethodView>('/api/admin/payment-methods', { code });
  }

  addField(code: string, field: AddFieldRequest): Observable<PaymentMethodView> {
    return this.http.post<PaymentMethodView>(`/api/admin/payment-methods/${encodeURIComponent(code)}/fields`, field);
  }

  removeField(code: string, fieldId: number): Observable<PaymentMethodView> {
    return this.http.delete<PaymentMethodView>(
      `/api/admin/payment-methods/${encodeURIComponent(code)}/fields/${fieldId}`,
    );
  }
}

/** Client portal API (/api/clients/me). */
@Injectable({ providedIn: 'root' })
export class PortalApi {
  private readonly http = inject(HttpClient);

  overview(): Observable<ClientOverview> {
    return this.http.get<ClientOverview>('/api/clients/me');
  }

  updateUrls(urls: ClientUrls): Observable<ClientOverview> {
    return this.http.put<ClientOverview>('/api/clients/me/urls', urls);
  }

  setMethodActive(merchantId: string, code: string, active: boolean): Observable<MerchantView> {
    return this.http.put<MerchantView>(
      `/api/clients/me/merchants/${encodeURIComponent(merchantId)}/payment-methods/${encodeURIComponent(code)}`,
      { active },
    );
  }

  setMethodConfig(merchantId: string, code: string, values: Record<string, string>): Observable<MerchantView> {
    return this.http.put<MerchantView>(
      `/api/clients/me/merchants/${encodeURIComponent(merchantId)}/payment-methods/${encodeURIComponent(code)}/config`,
      { values },
    );
  }
}

/** Readable message from an RFC 9457 problem response (client-service error format). */
export function errorMessage(error: unknown): string {
  if (error instanceof HttpErrorResponse) {
    const body = error.error as { detail?: string; errors?: Record<string, string> } | null;
    if (body?.errors && Object.keys(body.errors).length > 0) {
      return Object.entries(body.errors)
        .map(([field, message]) => `${field}: ${message}`)
        .join('; ');
    }
    if (body?.detail) return body.detail;
    if (error.status === 0) return 'The server is not reachable. Try again in a moment.';
    if (error.status === 403) return 'You are not allowed to do this.';
  }
  return 'Something went wrong. Try again.';
}
