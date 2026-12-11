# Work plan

Source of truth: the course specification (SEP 2026/27). Diagrams in `diagrams/` are our design and may
contain mistakes – when they disagree with the specification, the specification wins.

## Team (three members – split by functionality, as given in the specification)

| | Checkpoint 1 (15 pts) | Final defense (35 pts) | Performance tests |
|---|---|---|---|
| **Student 1** | PSP Dashboard – client and admin portal | PayPal + special cases 1, 3, 4 | 1 point |
| **Student 2 (Mima)** | Card payment + payment form validation | Session extension, expiry notifications, special cases 6, 7 | 2 points |
| **Student 3 (Nikola)** | Parking system, session activation, QR payment | Crypto payment + special cases 2, 5, 8 | 1 point |
| **Together** | System design, data model, sequence diagrams | PCI DSS (req. 3, 4, 7, 8, 10), high availability, scaling | |

Special cases: 1 amount change during payment · 2 status check when services are down · 3 user abandons the
payment · 4 double payment · 5 delayed confirmation · 6 concurrent extension · 7 parking expires during
extension payment · 8 concurrent payments to/from the same account.

## Where our parts meet (agree on these contracts first, then work in parallel with mocks)

Proposal with the exact requests and responses: [`docs/api/payment-contracts.md`](api/payment-contracts.md).

| Contract | Provided by | Used by |
|---|---|---|
| Client credentials (MERCHANT_ID, API key), active payment methods and their settings | PSP Dashboard (client-service) | transaction init validation, checkout page, parking system |
| Transaction init API (spec Table 1) | card payment flow (transaction-service) | parking-service |
| Asynchronous status webhook + SUCCESS / FAILED / ERROR redirect | transaction-service → RabbitMQ → notification-service | parking-service (session activation) |
| PSP → bank request (spec Table 2), PSP authentication (mTLS) | card payment flow (card-plugin, bank-service) | QR payment (only step 4 differs) |
| Plug-in contract (Eureka metadata `payment-method`, init / status / refund endpoints) | together | every plug-in |

## Phases

### Phase 0 – foundation (done)
Repo structure, all services and frontends initialized, HTTPS everywhere with our own CA, mTLS PSP → bank,
AMQPS, Flyway schemas + JPA entities for the 5 databases, Docker Compose for the whole system, ECS logs + ELK.

### Phase 1 – checkpoint 1
1. Agree on the contracts above (request/response JSON, statuses, error format).
2. Everyone implements their checkpoint 1 part against mocks of the others.
3. Integrate the card payment end to end: parking → PSP init → checkout → card plug-in → bank form →
   reservation → status webhook → session activation. Then QR on the same flow.

### Phase 2 – final defense
PayPal, extension + notifications, crypto, special cases – each with its owner.

### Phase 3 – together
PCI DSS controls (requirements 3, 4, 7, 8, 10), multiple instances + 2 machines, performance tests
(for every scenario: when the problem occurs, which component is affected, which mechanism solves it).

## Open design notes (from the diagram review)

- Sequence 1 (card): idempotency on MERCHANT_ORDER_ID must already apply at step 2 (init – double click on
  "continue to payment"), and step 5 must not create two PAYMENT_URLs for the same transaction (special case 4).
- Sequence 5 (extension): define a timeout for `EXTENSION_IN_PROGRESS` when the buyer abandons the payment,
  and the rule when "old expiry + extra time" is already in the past when the confirmation arrives.
- Refund with the same payment method also applies to crypto (needs the buyer's refund address).
- PayPal does not support RSD – the PayPal plug-in must convert the amount.
- Bank: the purchase is complete when the funds are reserved (no clearing & settlement), so the merchant's
  `account.balance` must not be updated on every payment – otherwise 2000 concurrent payments wait for the
  same database row (performance test 1, special case 8).
