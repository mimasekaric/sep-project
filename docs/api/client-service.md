# client-service API

PSP clients, merchants and payment methods, and the login of the PSP Dashboard.
Code: `psp/client-service`. UI: `psp/psp-dashboard` (https://localhost:4202).

Errors always use RFC 9457 problem details:

```json
{ "status": 409, "title": "Conflict", "detail": "At least one payment method must stay active" }
```

Validation errors (400) also have `errors`: `{ "field": "message" }`.

## Internal API (other PSP services)

`https://client-service:9001/internal/...`. psp-gateway does **not** route it (404 from outside).

**Authentication: mTLS.** The caller presents its own service certificate. Only these CNs are allowed:
`transaction-service`, `notification-service`, `status-check-service` and the four plug-ins. Any other
certificate, or none, gets 401.

In Spring, call it with the auto-configured `RestClient.Builder`. It already uses the `sep` SSL bundle, so it
sends the service's certificate. Mark it `@LoadBalanced` to resolve `client-service` through Eureka:

```java
@Bean @LoadBalanced
RestClient.Builder loadBalanced(RestClient.Builder builder) { return builder; }

record AuthRequest(String merchantId, String apiKey) {}

restClientBuilder.baseUrl("https://client-service").build()
    .post().uri("/internal/merchants/authenticate")
    .body(new AuthRequest(merchantId, apiKey))
    .retrieve().body(AuthenticatedMerchant.class);
```

### `POST /internal/merchants/authenticate`

Checks MERCHANT_ID + API key from a transaction init request (spec Table 1). Used by transaction-service.

```json
// request
{ "merchantId": "PARKING-001", "apiKey": "dev-api-key-parking" }
// 200
{ "clientId": 1, "clientName": "Online Parking", "merchantId": "PARKING-001", "merchantName": "Online Parking",
  "paymentMethods": ["CARD", "CRYPTO", "PAYPAL", "QR"],
  "successUrl": "https://localhost:4200/payment/success",
  "failedUrl": "https://localhost:4200/payment/failed",
  "errorUrl": "https://localhost:4200/payment/error" }
```

- `paymentMethods` lists only the **active** methods whose required settings are all filled in. These are the
  ones the checkout page offers.
- A wrong key, an unknown MERCHANT_ID, or a key of another client all get the same 401.

### `GET /internal/merchants/{merchantId}`

Everything needed to process a payment and notify the client: the webhook URL, the HMAC secret that signs the
webhook (notification-service), and the settings of each active method (plug-ins). Returns 404 for an unknown
merchant.

`hmacSecret` is returned **only to notification-service** (certificate CN), the only service that signs webhooks.
Every other caller gets `"hmacSecret": null` (PCI DSS 7: access only for those who need it).

```json
{ "clientId": 1, "clientName": "Online Parking", "merchantId": "PARKING-001", "merchantName": "Online Parking",
  "webhookUrl": "https://parking-gateway:8080/api/psp-webhook/payments",
  "successUrl": "...", "failedUrl": "...", "errorUrl": "...",
  "hmacSecret": "dev-hmac-secret-parking",
  "paymentMethods": [ { "code": "CARD", "config": { "bankMerchantId": "ACQ-100001" } }, ... ] }
```

`config` is an object `{key: value}` (string values) with the settings of the method; secret settings are
decrypted. Only active methods with every required setting filled in are listed.

### Payment method settings

Every payment method defines its settings (`payment_method_field`): a `key` the plug-in reads, a `label` shown in
the Dashboard, `required`, and `secret`. The super admin adds or removes them in the Dashboard (*Payment
methods*), so a new plug-in needs no schema or code change. Each merchant has one value per setting
(`merchant_method_config`); the super admin and the client's administrator fill them in.

- A **required** setting without a value makes the method *incomplete*: it is not offered at checkout and not
  returned by the internal API until it is filled in.
- A **secret** setting (e.g. a provider API key) is stored AES-256-GCM encrypted and never sent to the browser
  again (`value: null, hasValue: true`). Saving it empty keeps the stored value.
- A **locked** setting is read by the plug-in code (the ones in the table below). It cannot be removed (409);
  settings the super admin adds later are not locked.
- Values are at most 500 characters; unknown keys are rejected (400).

Locked settings (read by the plug-ins):

| Method | Key | Meaning |
|---|---|---|
| CARD, QR | `bankMerchantId` | the MERCHANT_ID agreed with the acquirer bank (spec Table 2) |
| PAYPAL | `payeeEmail` | PayPal account that receives the money |
| CRYPTO | `wallet` | wallet address |

## Dashboard API (through psp-gateway, `https://localhost:9000`)

**Authentication:** `Authorization: Bearer <token>`. Login goes in steps, and every step returns
`{token, expiresAt, step, user}`. Each step token allows only the endpoint of the next step:

```
login ──► PASSWORD_CHANGE ──► change-password ──┐      (only on first login / after a password reset)
   │                                            ▼
   └──────────────────────────────────► MFA_SETUP ──► mfa/setup + mfa/confirm ──► AUTHENTICATED
   └──────────────────────────────────► MFA_VERIFY ─► mfa/verify ───────────────► AUTHENTICATED
```

- Only the `AUTHENTICATED` token opens `/api/admin/**` or `/api/clients/**`. It is a JWT (HS256 with
  `PSP_JWT_SECRET`) valid for **15 minutes** (PCI DSS 8.2.8). Step tokens are valid for 5 minutes. There is no
  refresh token.
- **MFA (PCI DSS 8.4)** uses TOTP (RFC 6238): an Authenticator app (Google/Microsoft Authenticator...), 6 digits,
  a 30 s period, and ±1 period of clock drift.
  - First login: `mfa/setup` returns a QR code to scan, and `mfa/confirm` with the first code turns MFA on.
  - Later logins: `mfa/verify`.
  - A code cannot be used twice.
  - The key is stored encrypted with AES-256-GCM, using a key derived from `PSP_ENCRYPTION_KEY`.
  - Lost phone: the super admin resets MFA, and the user pairs a new app at the next login.
- Login rules (PCI DSS 8.3):
  - 5 failed attempts lock the account for 30 minutes (423). Wrong passwords and wrong MFA codes count together.
    The counter is reset only when the whole login succeeds.
  - Passwords need at least 12 characters, with letters and digits, and must not contain the username.
  - A new client must change the password at the first login.
- Wrong password and wrong MFA code both return 401. The Dashboard does not treat that as an expired session.

| Method | Path | Role | Body / result |
|---|---|---|---|
| GET | `/api/admin/clients` | SUPER_ADMIN | list of clients |
| POST | `/api/admin/clients` | SUPER_ADMIN | register a client with its first merchant and administrator; returns the MERCHANT_ID, API key, HMAC secret and temporary password **once** |
| GET | `/api/admin/clients/{id}` | SUPER_ADMIN | merchants (methods with their settings), administrators |
| POST | `/api/admin/clients/{id}/merchants` | SUPER_ADMIN | add a merchant `{name, paymentMethods}` |
| POST | `/api/admin/clients/{id}/api-key` | SUPER_ADMIN | new API key (shown once); the old one stops working at once |
| POST | `/api/admin/users/{id}/reset-password` | SUPER_ADMIN | new temporary password; also unlocks the account (MFA stays paired) |
| POST | `/api/admin/users/{id}/reset-mfa` | SUPER_ADMIN | 204; removes the paired app (lost phone) |
| PUT | `/api/admin/merchants/{merchantId}/payment-methods/{code}` | SUPER_ADMIN | `{active}` |
| PUT | `/api/admin/merchants/{merchantId}/payment-methods/{code}/config` | SUPER_ADMIN | `{values: {key: value}}`; 400 if a required setting stays empty |
| GET / POST | `/api/admin/payment-methods` | SUPER_ADMIN | list (with settings) / add a plug-in code `{code}`, with no restart |
| POST | `/api/admin/payment-methods/{code}/fields` | SUPER_ADMIN | new setting `{key, label, required, secret}`; 409 if the key exists |
| DELETE | `/api/admin/payment-methods/{code}/fields/{fieldId}` | SUPER_ADMIN | removes the setting and every merchant's value of it; 409 for a locked setting |
| GET | `/api/clients/me` | CLIENT | own client, URLs, merchants and methods with their settings (secrets never) |
| PUT | `/api/clients/me/urls` | CLIENT | `{webhookUrl, successUrl, failedUrl, errorUrl}` (https only) |
| PUT | `/api/clients/me/merchants/{merchantId}/payment-methods/{code}` | CLIENT | `{active}`; a method the merchant never had is subscribed on activation |
| PUT | `/api/clients/me/merchants/{merchantId}/payment-methods/{code}/config` | CLIENT | `{values: {key: value}}`, as for the super admin |

**Rule from the spec:** a merchant always keeps at least one active method. Deactivating the last one returns
409. Changes take a row lock on the merchant, so two parallel deactivations cannot both pass the check.

## Credentials

- **API key:** `psp_` + 256 random bits. Only its SHA-256 is stored.
- **HMAC secret:** 256 random bits. It is needed in clear text to sign the webhooks, so it is stored AES-256-GCM
  encrypted instead of hashed (same `FieldEncryption` as the MFA key). It is decrypted only for
  `GET /internal/merchants/{merchantId}` called by notification-service (mTLS). The seed keeps readable values
  (`dev-hmac-secret-parking`, ...), and client-service encrypts any plain value at startup.
- **Temporary password:** 16 characters, stored as BCrypt.
- **MFA key:** 160 random bits (Base32). It is stored AES-256-GCM encrypted (`v1:` + base64 of IV, ciphertext and tag).
- **MERCHANT_ID:** generated by the PSP, e.g. `MER-7KX2Q9HD`. The seeded merchants use readable ids
  (`PARKING-001`).

Every change is written to the `AUDIT` logger as ECS JSON (`event.action`, `event.outcome`, `user.name`),
for example `user-login`, `user-login-password`, `mfa-setup-confirm`, `mfa-verify`, `mfa-reset`,
`client-register`, `api-key-rotate`, `payment-method-deactivate`, `payment-method-config` and
`payment-method-field-add`.
No password, key, secret, MFA code or token is ever logged.
