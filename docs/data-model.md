# Data model – implemented schema

Five PostgreSQL databases, one per service. The schema is created by Flyway
(`<service>/src/main/resources/db/migration/V1__init.sql`); JPA entities only validate it.

`diagrams/data-model.png` is the original design (Serbian names). The implemented schema follows it with
the changes below – **update the diagram accordingly**.

## Name mapping

| Database | Diagram | Implemented |
|---|---|---|
| user_db | korisnik | `app_user` |
| parking_db | zona, tarifa, vozilo, parking_nalog, parking_sesija, istorija_sesije | `parking_zone`, `tariff`, `vehicle`, `parking_order`, `parking_session`, `session_history` |
| client_db | klijent, psp_korisnik, prodavac, nacin_placanja, metoda_prodavca | `client`, `psp_user`, `merchant`, `payment_method`, `merchant_payment_method` |
| transaction_db | transakcija, istorija_transakcije, outbox_dogadjaj, paypal_detalji, kripto_detalji | `payment_transaction`, `transaction_history`, `outbox_event`, `paypal_details`, `crypto_details` |
| bank_db | klijent_banke, racun, kartica, trgovac, placanje, kursna_lista | `bank_customer`, `account`, `card`, `merchant`, `payment`, `exchange_rate` |

Columns are translated the same way (e.g. `pocetak`/`kraj` → `start_time`/`end_time`,
`lozinka_hes` → `password_hash`, `istice` → `expires_at`).

## Changes compared to the diagram

| Change | Why |
|---|---|
| `app_user`, `payment_transaction`, `parking_zone`, `start_time`/`end_time` | `user`, `transaction`, `zone` and `end` are SQL keywords |
| `payment_transaction.public_id` (UUID, unique) | the checkout URL must not contain a guessable sequential id |
| `payment_transaction.expires_at` | abandoned payments expire (special case 3) |
| `payment` (bank): `UNIQUE (merchant_id, stan)` | a repeated PSP request never creates a second payment |
| new table `mobile_session` (bank, `V2__mobile_session.sql`): `token_hash`, `customer_id`, `expires_at` | logins of the mobile banking app; only the SHA-256 hash of the login token is stored |
| `psp_user.failed_login_attempts`, `locked_until` | account lockout after failed logins (PCI DSS 8.3.4) |
| `vehicle`: `UNIQUE (user_id, license_plate)` | the same vehicle cannot be added twice |
| `merchant_id` always means the MERCHANT_ID string of the specification; foreign keys to a merchant use this unique column (`merchant_payment_method.merchant_id`, bank `payment.merchant_id`) | in English the diagram's `prodavac_id` / `trgovac_id` and `merchant_id` would mean two different things |
| `TIMESTAMP` → `TIMESTAMPTZ` (Java `Instant`, UTC) | no time zone confusion for parking expiry and payment deadlines |
| `CHAR(n)` → `VARCHAR(n)` with a `CHECK` (currency `^[A-Z]{3}$`, card expiry `MM/YY`) | same meaning, simpler JPA mapping |
| `payment_method` is seeded with `CARD`, `QR`, `PAYPAL`, `CRYPTO`; the code is a string (not an enum) in the PSP | a new plug-in needs no code change in the PSP core |
