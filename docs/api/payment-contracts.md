# Payment contracts (checkpoint 1)

**Status: proposal.** Agree on it as a team before coding, then change it only by agreement (and update this file).
These are the points where the work of different people meets (docs/PLAN.md, "Where our parts meet").
Everyone builds against this file, with mocks of the other side, so that integration has no surprises.

Flow (sequence diagram 1, card):

```
parking-service ──(1) init──► psp-gateway ► transaction-service ──► psp-checkout (buyer picks a method)
                                                   │
                                                   ├─(2) plug-in contract──► card-plugin / qr-plugin ──(3) Table 2──► bank-service
                                                   │                               ▲                                    │
                                                   │                               └──────── result (step 10) ─────────┘
                                                   └─ RabbitMQ ► notification-service ──(4) webhook──► parking-service
parking-service ──(5) status check──► psp-gateway ► transaction-service      (special case 5: no reliance on redirects)
```

The client credentials API is already done: [client-service.md](client-service.md)
(`/internal/merchants/authenticate`, `/internal/merchants/{merchantId}`).

## 0. Conventions (all contracts)

| | Rule |
|---|---|
| JSON names | camelCase. The specification's names map 1:1: `MERCHANT_ORDER_ID` → `merchantOrderId`, `STAN` → `stan`, ... |
| Amount | **string** with 2 decimals: `"250.00"` (never a float). Must be > 0. Java: `BigDecimal` |
| Currency | ISO 4217, 3 capital letters (`RSD`, `EUR`, `USD`). Every currency is allowed (spec); QR converts to RSD |
| Time | ISO 8601 in UTC: `"2026-12-05T18:30:00Z"`. Java: `Instant` |
| IDs | `merchantOrderId`: UUID made by the parking system (spec: random). `transactionId`: the PSP's `public_id` UUID (never the sequential DB id) |
| Errors | RFC 9457 problem details, as in client-service: `{"status": 409, "title": "Conflict", "detail": "..."}`; validation errors also have `errors: {field: message}` |
| Transport | HTTPS only. Between PSP services and PSP ↔ bank: mTLS with the service certificate (CN allowlist) |
| Logging | Never log the API key, HMAC secret, PAN, CVV or signatures. Log `transactionId`, `merchantOrderId`, `stan` |

Statuses:

| Where | Values |
|---|---|
| PSP transaction (`TransactionStatus`) | `CREATED` (init done) → `PENDING` (method chosen, buyer at bank/PayPal/...) → `SUCCESS` / `FAILED` / `ERROR` / `EXPIRED` / `CANCELLED`, later `REFUNDED` |
| Bank payment (`PaymentStatus`) | `CREATED` → `RESERVED` (= success, spec note) / `DECLINED` / `EXPIRED` / `ERROR`, later `REFUNDED` |
| Sent to the client (webhook, status check) | `SUCCESS`, `FAILED`, `ERROR`, `EXPIRED`, `CANCELLED`, `REFUNDED` (+ `CREATED`/`PENDING` in a status check) |

Mapping bank → PSP: `RESERVED` → `SUCCESS`, `DECLINED` → `FAILED`, `EXPIRED` → `EXPIRED`, `ERROR` → `ERROR`.
Final statuses never change, except `SUCCESS` → `REFUNDED`.

---

## 1. Transaction init (parking-service → PSP) — spec Table 1

Owners: Nikola (caller), Mima (transaction-service).

```
POST https://localhost:9000/api/payments/init     (psp-gateway → transaction-service; route /api/payments/** exists)
X-API-Key: dev-api-key-parking
Content-Type: application/json

{
  "merchantId": "PARKING-001",
  "amount": "250.00",
  "currency": "RSD",
  "merchantOrderId": "6f1c2b8e-5d0a-4c39-9a51-0d3f7c2a9e10",
  "merchantTimestamp": "2026-12-05T18:30:00Z"
}
```

Table 1 → where each field is:

| Table 1 | Here |
|---|---|
| MERCHANT_ID | `merchantId` in the body |
| MERCHANT_PASSWORD / API_KEY | `X-API-Key` header, so it stays out of logged or stored request bodies |
| AMOUNT, CURRENCY, MERCHANT_ORDER_ID, MERCHANT_TIMESTAMP | body |
| SUCCESS_URL, FAILED_URL, ERROR_URL | **not sent**. The PSP stores them per client (PSP Dashboard), as spec note 1b allows |

transaction-service checks the credentials with `POST /internal/merchants/authenticate` (client-service). That call
also returns the active methods and the three URLs.

Responses:

| Status | When | Body |
|---|---|---|
| 201 | new transaction | `{"transactionId": "a3e1...", "paymentUrl": "https://localhost:4201/checkout/a3e1...", "status": "CREATED", "expiresAt": "..."}` |
| 200 | **same** `merchantOrderId` again with the same amount and currency (double click, retry after a timeout — special case 4) | the same body as the first time; no second transaction |
| 400 | validation (amount ≤ 0, bad currency, missing field) | problem + `errors` |
| 401 | wrong MERCHANT_ID / API key (same message for every mismatch) | problem |
| 409 | same `merchantOrderId` with a **different** amount or currency (special case 1: the price must not change during payment) | problem |

The parking system then redirects the buyer to `paymentUrl` (psp-checkout, port 4201).
The transaction expires after **15 minutes** without a final status (special case 3, `expires_at`); then it becomes
`EXPIRED` and a webhook is sent.

Idempotency is enforced by the database: `UNIQUE (merchant_id, merchant_order_id)` in `payment_transaction`.
On a unique-key conflict, read the existing row and compare it; do not check first and insert after.

## 2. Plug-in contract (transaction-service → every payment plug-in)

Owners: together. Implemented by card-plugin and qr-plugin (Mima, Nikola) now, by paypal-plugin and crypto-plugin later.
A new method = a new plug-in that implements this contract and registers in Eureka. The PSP core does not change
(spec: pluggable).

- **Discovery:** Eureka metadata `payment-method: CARD` (already in `card-plugin/application.yml`). transaction-service
  picks the instance whose `payment-method` equals the method the buyer chose. Calls go through `lb://` and mTLS.
- **Authentication:** mTLS. A plug-in accepts only CN `transaction-service`. transaction-service's
  `/internal/**` accepts only the plug-in CNs (`card-plugin`, `qr-plugin`, `paypal-plugin`, `crypto-plugin`).

### 2.1 Start a payment

```
POST https://<plugin>/plugin/payments
{
  "transactionId": "a3e1...",
  "amount": "250.00",
  "currency": "RSD",
  "stan": 104233,                                  // generated by transaction-service, unique (spec Table 2)
  "pspTimestamp": "2026-12-05T18:31:10Z",
  "config": {"bankMerchantId": "ACQ-100001"},      // the merchant's settings of this method from client-service
  "merchantName": "Online Parking",
  "returnUrl": "https://localhost:4201/checkout/a3e1.../result",  // where the bank / PayPal sends the buyer back
  "expiresAt": "2026-12-05T18:45:00Z"
}
→ 201 { "redirectUrl": "https://localhost:4203/pay/7c9d...", "providerPaymentId": "7c9d...", "expiresAt": "..." }
```

- `providerPaymentId` is the provider's id: bank PAYMENT_ID, PayPal order id, crypto address.
- **Idempotent on `transactionId`:** a repeated call returns the same `redirectUrl` and never creates a second
  PAYMENT_URL (plan note on step 5; special case 4).
- Methods that do not use `stan` / `pspTimestamp` (PayPal, crypto) ignore them.

### 2.2 Final result (plug-in → transaction-service)

The plug-in calls this when it learns the result: a bank notification for card and QR, a PayPal capture, a crypto
confirmation.

```
POST https://transaction-service/internal/transactions/{transactionId}/result
{
  "status": "SUCCESS",                         // SUCCESS | FAILED | ERROR | EXPIRED
  "providerPaymentId": "7c9d...",
  "globalTransactionId": "GTX-20261205-000123", // bank: GLOBAL_TRANSACTION_ID; PayPal: capture id; crypto: tx hash
  "providerTimestamp": "2026-12-05T18:33:02Z",  // bank: ACQUIRER_TIMESTAMP
  "stan": 104233
}
→ 204    (same result again → 204; a different final status for a finished transaction → 409)
```

transaction-service stores the status, `transaction_history` and an `outbox_event` in **one** DB transaction.
The outbox publishes to RabbitMQ (section 4).

### 2.3 Status (used when a result is late or lost — special case 2)

```
GET https://<plugin>/plugin/payments/{transactionId}/status
→ 200 { "status": "PENDING" | "SUCCESS" | ..., "providerPaymentId", "globalTransactionId", "providerTimestamp" }
```

The card and QR plug-ins answer it by asking the bank (section 3.3). status-check-service calls it for `PENDING`
transactions that have had no result for too long.

### 2.4 Refund (final defense; the spec requires a refund with the same method)

```
POST https://<plugin>/plugin/payments/{transactionId}/refund   { "amount": "250.00", "currency": "RSD" }
→ 200 { "status": "REFUNDED" }
```

## 3. PSP → bank (card-plugin / qr-plugin → bank-service) — spec Table 2

Owners: Mima (card-plugin, bank-service). Nikola uses the same API for QR.
Base URL: `https://bank-service:7000/api/psp/**`. It is already protected: mTLS, CN `card-plugin` or `qr-plugin`
(bank `SecurityConfig`).

### 3.1 Create a payment (steps 6–7)

```
POST https://bank-service:7000/api/psp/payments
{
  "merchantId": "ACQ-100001",          // the bank's MERCHANT_ID (from the method settings), NOT the PSP one (spec)
  "amount": "250.00",
  "currency": "RSD",
  "stan": 104233,
  "pspTimestamp": "2026-12-05T18:31:10Z",
  "method": "CARD",                    // CARD | QR
  "returnUrl": "https://localhost:4201/checkout/a3e1.../result",
  "notifyUrl": "https://card-plugin:9011/plugin/bank/notifications"
}
→ 201 { "paymentId": "7c9d...", "paymentUrl": "https://localhost:4203/pay/7c9d...", "expiresAt": "...",
        "amountRsd": "250.00" }        // amountRsd only for QR (IPS supports only RSD)
```

- 400: validation. 404: unknown `merchantId`. 401: certificate not allowed.
- **Idempotent on `merchantId` + `stan`** (DB `UNIQUE (merchant_id, stan)`): the same request again returns the
  same `paymentId` / `paymentUrl`.
- `paymentUrl` is the bank's card form (or QR page) in bank-frontend (4203). It allows one attempt, it is limited in
  time, and the amount cannot be changed (spec step 4).

### 3.2 Result notification (bank → plug-in, steps 6/10)

```
POST {notifyUrl}                          (mTLS: the plug-in accepts only CN bank-service)
{
  "paymentId": "7c9d...",
  "merchantId": "ACQ-100001",
  "stan": 104233,
  "status": "RESERVED",                   // RESERVED | DECLINED | EXPIRED | ERROR
  "globalTransactionId": "GTX-20261205-000123",
  "acquirerTimestamp": "2026-12-05T18:33:02Z"
}
→ 204
```

- The bank retries until it gets a 2xx (the same notification can arrive more than once, so the plug-in must be
  idempotent).
- After the payment the bank redirects the buyer to `returnUrl` (step 13). The checkout page shows the status and
  sends the buyer to the client's URL.

### 3.3 Status check (steps 17–18, "PSP gets no answer from the bank")

```
GET https://bank-service:7000/api/psp/payments?merchantId=ACQ-100001&stan=104233&pspTimestamp=2026-12-05T18:31:10Z
→ 200  same body as 3.2 (status can also be CREATED) · 404 no such payment (the create request never arrived → safe to create again)
```

Implemented in bank-service (`PspStatusController`). The body is the same `PspResultNotice` the bank sends to the
card plug-in (`stan`, `paymentId`, `status`, `globalTransactionId`, `acquirerTimestamp`). An unpaid payment past its
`expiresAt` is saved as `EXPIRED` here. The QR plug-in asks this until the status is final (sequence 2, steps 12-13).

### 3.4 Mobile bank app (bank-mobile → bank-service, QR step 4)

Owner: Nikola. `Authorization: Bearer <token>` on everything except login; the token lasts 30 min.

| Request | Response |
|---|---|
| `POST /api/mobile/login {username, password}` | `{token, name, expiresAt}` · 401 `INVALID_LOGIN` |
| `POST /api/mobile/logout` | 204 |
| `GET /api/mobile/accounts` | `[{accountNumber, balance, currency}]` |
| `POST /api/mobile/qr/preview {qrText}` | `{paymentId, payeeName, payeeAccount, amountRsd, purpose, payerAccount, payerBalance}` · 400 `INVALID_QR` |
| `POST /api/mobile/qr/pay {qrText}` | `{status: RESERVED\|DECLINED\|EXPIRED, amountRsd, balance}` · 409 `PAYMENT_ALREADY_PROCESSED` |

The bank finds the payment by the payee account (`R`) and the STAN in the reference (`RO`), and refuses a code
whose amount (`I`) differs from the stored one. It pays from the logged-in customer's RSD account.

### 3.5 Refund (final defense)

`POST /api/psp/payments/{paymentId}/refund` → `{"status": "REFUNDED"}`. It releases the reservation.

## 4. Status webhook (PSP → parking-service)

Owners: notification-service (PSP side, together) → Nikola (parking-service).

### 4.1 Inside the PSP: RabbitMQ (transaction-service → notification-service)

transaction-service saves the status event in `outbox_event` in the same database transaction as the status change.
`OutboxPublisher` sends unsent events every 2 s to exchange `payment.status` (topic), routing key
`status.<merchantId>`, and marks them as sent. The message body is the outbox payload (`PaymentStatusEvent`), the
AMQP `messageId` is the event id (made from the outbox row id, so it is the same if the event is sent again).
If RabbitMQ is down the events stay unsent and are sent later.

notification-service reads queue `payment.status.webhook` (bound with `status.#`), looks up `webhookUrl` and
`hmacSecret` with `GET /internal/merchants/{merchantId}` (client-service, mTLS), turns the event into the webhook
body below and sends it. Both services declare the exchange, queue and binding.

Implemented now: one queue for all clients. Later (performance tests 2 and 3): one queue / consumer per client, so a
slow client does not delay the others.

### 4.2 The webhook

```
POST {webhookUrl}          dev parking: https://parking-gateway:8080/api/psp-webhook/payments
Content-Type: application/json
X-PSP-Event-Id: 0b9f6a3e-...                    // unique per event; the same on every retry
X-PSP-Timestamp: 1796495582                     // unix seconds when the request is sent
X-PSP-Signature: sha256=5d41402abc4b2a76b9719d911017c592...

{
  "eventId": "0b9f6a3e-...",
  "transactionId": "a3e1...",
  "merchantId": "PARKING-001",
  "merchantOrderId": "6f1c2b8e-5d0a-4c39-9a51-0d3f7c2a9e10",
  "status": "SUCCESS",
  "amount": "250.00",
  "currency": "RSD",
  "paymentMethod": "CARD",
  "globalTransactionId": "GTX-20261205-000123",
  "occurredAt": "2026-12-05T18:33:02Z"
}
→ any 2xx = received
```

**Signature:** `hex(HMAC-SHA256(hmacSecret, X-PSP-Timestamp + "." + rawBody))`, computed over the exact bytes of
the body. Dev secret of Online Parking: `dev-hmac-secret-parking`.

The parking service must:

1. compute the signature over the **raw** body (before JSON parsing) and compare it in constant time
   (`MessageDigest.isEqual`); reject a timestamp older than 5 minutes (replay) → 401;
2. find the order by `merchantOrderId` and check that `amount` and `currency` equal the order (spec: no tampering
   with amount or currency) → otherwise do not activate, log it;
3. process each order only once: the same webhook can arrive again (retries). A second `SUCCESS` for a paid order
   is just a 200;
4. activate the session **only** on `SUCCESS` (spec 6a); store `globalTransactionId` (spec 6b);
5. answer quickly (< 5 s); do slow work after answering.

**Retries (PSP side):** for a non-2xx answer or a timeout (5 s), notification-service retries after 10 s, 30 s,
1.5 min, 4.5 min and 13.5 min (6 tries in about 20 min, `spring.rabbitmq.listener.simple.retry`), then drops the
event. The status check (section 5) covers anything still missed.

Java check for parking-service (sketch):

```java
String expected = "sha256=" + HexFormat.of().formatHex(hmacSha256(secret, timestamp + "." + rawBody));
boolean valid = MessageDigest.isEqual(expected.getBytes(UTF_8), signatureHeader.getBytes(UTF_8))
        && Math.abs(Instant.now().getEpochSecond() - Long.parseLong(timestamp)) <= 300;
```

### 4.3 Redirect of the buyer

After the final status the checkout page sends the buyer to the client's URL:
`SUCCESS` → `successUrl`, `FAILED` / `EXPIRED` / `CANCELLED` → `failedUrl`, `ERROR` → `errorUrl`.
It appends `?merchantOrderId=<id>`. The parking page shows the status by asking **its own backend**. A redirect never
activates a session, because anyone can open that URL.

## 5. Status check (parking-service → PSP) — special case 5

Implemented in transaction-service (`PaymentStatusController`). A `CREATED` transaction past its expiry time is
reported as `EXPIRED`.

```
GET https://localhost:9000/api/payments/status?merchantId=PARKING-001&merchantOrderId=6f1c2b8e-...
X-API-Key: dev-api-key-parking
→ 200  the webhook body without eventId (status can also be CREATED / PENDING) · 404 unknown order · 401
```

Lookup by `globalTransactionId` (spec 6b): `GET /api/payments/status?merchantId=...&globalTransactionId=...`.
The parking system uses this for orders still `PENDING` some time after the redirect, and when it starts after
being down.

## 6. Mocks for working in parallel

| Who | Mock of | Minimal mock |
|---|---|---|
| Nikola (parking) | PSP init + webhook | Answer section 1 with a fixed `paymentUrl` pointing to your own "fake checkout" page; its button sends the section 4 webhook signed with `dev-hmac-secret-parking` |
| Mima (transaction-service) | parking caller | `curl` / HTTP file with section 1 requests (double click = send twice) |
| Mima (card-plugin) | bank | Return section 3.1 with a fixed `paymentUrl`; call your own `notifyUrl` with 3.2 |
| QR (Nikola) | — | Same bank API with `method: "QR"`; only the bank page differs (spec: only step 4 differs) |

Dev credentials: merchant `PARKING-001`, API key `dev-api-key-parking`, HMAC secret `dev-hmac-secret-parking`,
bank MERCHANT_ID `ACQ-100001` (CARD config of PARKING-001).
