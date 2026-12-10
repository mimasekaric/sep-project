// Shapes of the client-service API (com.sep.clientservice.*Dtos).

export type Role = 'SUPER_ADMIN' | 'CLIENT';

export interface CurrentUser {
  username: string;
  role: Role;
  clientId: number | null;
  clientName: string | null;
  mustChangePassword: boolean;
  mfaEnabled: boolean;
}

/**
 * Where the user is in the login flow (client-service AuthStep).
 * Only AUTHENTICATED gives access to the portals; the other steps allow just their own endpoint.
 */
export type AuthStep = 'PASSWORD_CHANGE' | 'MFA_SETUP' | 'MFA_VERIFY' | 'AUTHENTICATED';

export interface LoginResponse {
  token: string;
  expiresAt: string;
  step: AuthStep;
  user: CurrentUser;
}

/** Pairing data for an Authenticator app (Google/Microsoft Authenticator, ...). */
export interface MfaSetupResponse {
  /** QR code as an SVG data URI */
  qrCode: string;
  /** Base32 key for manual entry */
  secret: string;
  otpauthUri: string;
}

export interface MethodState {
  code: string;
  subscribed: boolean;
  active: boolean;
  /** JSON object as text; only in admin views */
  config: string | null;
}

export interface MerchantView {
  merchantId: string;
  name: string;
  paymentMethods: MethodState[];
}

export interface ClientUrls {
  webhookUrl: string;
  successUrl: string;
  failedUrl: string;
  errorUrl: string;
}

export interface ClientSummary {
  id: number;
  name: string;
  merchantIds: string[];
  usernames: string[];
}

export interface UserView {
  id: number;
  username: string;
  mustChangePassword: boolean;
  mfaEnabled: boolean;
  locked: boolean;
  lockedUntil: string | null;
}

export interface ClientDetail extends ClientUrls {
  id: number;
  name: string;
  merchants: MerchantView[];
  users: UserView[];
}

export interface ClientOverview extends ClientUrls {
  id: number;
  name: string;
  merchants: MerchantView[];
}

export interface RegisterClientRequest extends ClientUrls {
  name: string;
  merchantName: string;
  adminUsername: string;
  paymentMethods: string[];
}

export interface RegisterClientResponse {
  clientId: number;
  merchantId: string;
  apiKey: string;
  hmacSecret: string;
  adminUsername: string;
  temporaryPassword: string;
}

export interface PaymentMethodView {
  id: number;
  code: string;
}

export interface ApiKeyResponse {
  clientId: number;
  apiKey: string;
}

export interface TemporaryPasswordResponse {
  username: string;
  temporaryPassword: string;
}
