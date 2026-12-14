# SEP 2026/27 – Online parking system + PSP + acquirer bank

Monorepo of the SEP course project: an online parking system that is paid through a
Payment Service Provider (PSP) with pluggable payment methods (card, IPS QR, PayPal, crypto)
and a simulated acquirer bank.

- Architecture, sequence diagrams and data model: [`docs/diagrams/`](docs/diagrams/)
- Work split and phases: [`docs/PLAN.md`](docs/PLAN.md)
- Implemented data model (English names, differences from the diagram): [`docs/data-model.md`](docs/data-model.md)
- APIs and contracts between services: [`docs/api/`](docs/api/)

## Structure

```
parking/   online parking system   parking-gateway, user-service, parking-service, parking-frontend
psp/       payment service provider eureka-server, psp-gateway, client-service, transaction-service,
                                    notification-service, status-check-service, plugins/*, psp-checkout, psp-dashboard
bank/      acquirer bank            bank-service, bank-frontend
certs/     TLS certificates         generate-certs.sh, services.txt (inventory), out/ (generated, never committed)
infra/     Docker images, nginx, RabbitMQ, ELK
docs/      diagrams and plans
```

Every backend service is a Spring Boot module of the root `pom.xml` (Java 23, Spring Boot 4.2, Spring Cloud 2026.0).
Every frontend is a separate Angular 21 application with its own `package.json`.

## Services and ports (HTTPS only)

| System | Service | Port | Database (host port) |
|---|---|---|---|
| Parking | parking-frontend | 4200 | |
| | parking-gateway | 8080 | |
| | user-service | 8081 | user_db (5433) |
| | parking-service | 8082 | parking_db (5434) |
| PSP | psp-checkout (payment method selection) | 4201 | |
| | psp-dashboard (client & admin portal) | 4202 | |
| | psp-gateway | 9000 | |
| | eureka-server | 8761 | |
| | client-service | 9001 | client_db (5435) |
| | transaction-service | 9002 | transaction_db (5436) |
| | notification-service | 9003 | |
| | status-check-service | 9004 | |
| | card / qr / paypal / crypto plug-in | 9011–9014 | |
| | RabbitMQ (AMQPS / management) | 5671 / 15671 | |
| Bank | bank-frontend (card form `/pay`, QR page `/qr`) | 4203 | |
| | bank-service | 7000 | bank_db (5437) |
| | bank-mobile (Expo app, see [its README](bank/bank-mobile/README.md)) / its HTTP dev proxy | 8090 / 7080 | |
| Logging | Kibana / Elasticsearch (profile `logging`) | 5601 / 9200 | |

## Prerequisites

- JDK 23 (`JAVA_HOME` must point to it – Maven uses `JAVA_HOME`, not `java` on the PATH)
- Node.js 22.12+ with **npm 11** (`npm install -g npm@11`) – npm 10.9.x fails to install Angular 21 dependencies
- Docker Desktop with at least 8 GB RAM (the system uses ~4 GB, ~6 GB with the ELK profile)
- Git Bash (for `certs/generate-certs.sh`; it uses `openssl` and `keytool`)

## First-time setup

```bash
cp .env.example .env              # then change every password in .env (letters and digits only)
bash certs/generate-certs.sh      # CA + one certificate per service -> certs/out/
```

Trust the CA in your browser once (otherwise every page shows a certificate warning):

```powershell
certutil -user -addstore Root certs\out\ca\ca.crt
```

Firefox: set `security.enterprise_roots.enabled = true` in `about:config`.

## Run

```bash
docker compose up -d --build                 # parking + PSP + bank
docker compose --profile logging up -d       # + Elasticsearch, Kibana, Filebeat
docker compose ps
docker compose logs -f transaction-service
docker compose down                          # add -v to also delete the databases
bash infra/smoke-test.sh                     # checks everything (add --logging for ELK)
```

After changing the code of a service, rebuild and restart **only that service** – two commands, because
`docker compose up -d --build <service>` (Compose 2.38) builds the new image but keeps the old container:

```bash
docker compose build transaction-service && docker compose up -d transaction-service
```

Manual checks (Git Bash). On Windows, curl uses Schannel which checks certificate revocation; our private CA
has no CRL, so add `--ssl-no-revoke`:

```bash
C="curl -s --ssl-no-revoke --cacert certs/out/ca/ca.crt"
$C https://localhost:9002/actuator/health          # {"status":"UP"}
$C https://localhost:9000/api/payments/ping         # psp-gateway -> transaction-service (through Eureka)
$C https://localhost:8080/api/parking/zones         # 401: parking-gateway needs a login token
$C -H "Content-Type: application/json" -d '{"email":"marko.markovic@example.com","password":"Password123!"}' \
   https://localhost:4200/api/auth/login            # nginx -> parking-gateway -> user-service (returns a token)
$C https://localhost:7000/api/psp/ping              # 401: no client certificate

# mTLS from inside the Docker network (Windows curl cannot send a PEM client certificate)
MSYS_NO_PATHCONV=1 docker run --rm --network sep_default -v C:/dev/sep/certs/out:/certs:ro curlimages/curl \
  -s --cacert /certs/ca/ca.crt --cert /certs/card-plugin/card-plugin.crt --key /certs/card-plugin/card-plugin.key \
  https://bank-service:7000/api/psp/ping            # {"client":"card-plugin","status":"ok"}
```

Eureka dashboard: https://localhost:8761 – RabbitMQ management: https://localhost:15671.

## Database migrations and test data

Nothing has to be run by hand: when a service starts, Flyway applies everything its database does not have yet.

- `src/main/resources/db/migration/V<n>__*.sql` – the **schema**. Never edit a pushed file; add `V2__...sql`.
- `src/main/resources/db/seed/R__dev_seed.sql` – **test data** (a repeatable migration: it runs after the schema
  and again whenever the file changes; fixed ids + `ON CONFLICT DO NOTHING`, so it never duplicates rows).
  It is on by default; `FLYWAY_LOCATIONS=classpath:db/migration` starts a service without it.
- Start again from empty databases: `docker compose down -v && docker compose up -d`.

Test accounts (every password is `Password123!`):

| Where | Login | Notes |
|---|---|---|
| Parking app (4200) | `marko.markovic@example.com`, `jelena.jovanovic@…`, `petar.petrovic@…`, `ana.anic@…`, `stefan.ilic@…` | Jelena and Petar have an active session |
| PSP Dashboard (4202) | `admin` (super admin), `parking-admin`, `webshop-admin`, `garages-admin`, `books-admin` | the last three must change the password at the first login; everyone pairs an Authenticator app at the first login (MFA, see below) |
| PSP API | merchant `PARKING-001`, API key `dev-api-key-parking` | other keys are listed in the client-service seed; API in [`docs/api/client-service.md`](docs/api/client-service.md), payment flow contracts in [`docs/api/payment-contracts.md`](docs/api/payment-contracts.md) |
| Bank (mobile app) | `marko`, `jelena`, `petar`, `ana`, `stefan` | bank MERCHANT_ID of the parking system: `ACQ-100001` |

PSP Dashboard MFA: the first login shows a QR code. Scan it with Google/Microsoft Authenticator, or enter the key
under "Can't scan it?". Every later login asks for the 6-digit code.
Each person pairs an app in their own database, so codes are not shared between machines. Lost the app?

- for a client administrator, the super admin uses "Reset two-step login" in the client's page;
- for `admin`, run
  `docker compose exec client-db psql -U client_service -d client_db -c "UPDATE psp_user SET mfa_enabled=false, mfa_secret_enc=NULL, mfa_last_step=NULL WHERE username='admin'"`.

Test cards (the bank stores only an HMAC of the PAN, keyed with `PAN_HMAC_KEY` from `.env`):

| PAN | Holder | Expiry | CVV | Result |
|---|---|---|---|---|
| 4242 4242 4242 4242 | MARKO MARKOVIC | 12/28 | 123 | OK |
| 5555 5555 5555 4444 | JELENA JOVANOVIC | 06/29 | 456 | OK |
| 4111 1111 1111 1111 | PETAR PETROVIC | 03/27 | 789 | OK |
| 5200 8282 8282 8210 | ANA ANIC | 09/28 | 321 | insufficient funds (balance 100 RSD) |
| 4000 0566 5566 5556 | STEFAN ILIC | 01/25 | 654 | expired card |

The bank also checks the holder name (case does not matter), so it must match the card.

The seeded parking orders, PSP transactions and bank payments belong together (same MERCHANT_ORDER_ID, STAN and
GLOBAL_TRANSACTION_ID), so history and status pages show consistent data.

## Developing one service

Run the infrastructure in Docker (databases, RabbitMQ, Eureka) and the service you work on from the IDE:

```bash
docker compose up -d user-db parking-db client-db transaction-db bank-db rabbitmq eureka-server
# if the whole system is running, stop the container of the service you start from the IDE (same port):
docker compose stop user-service
```

When a service is started from the IDE it reads the repo-root `.env` (see `spring.config.import` in its
`application.yml`) and connects to `localhost` (database host ports above, `https://localhost:8761/eureka/`).
`CERTS_DIR` in `.env` must be the absolute path of `certs/out`.

Frontends: `npm start` in the app folder serves `https://localhost:42xx` and proxies `/api` to its backend
(`proxy.conf.mjs`, certificate verified against our CA).
`npm test` (Vitest) fails with "Vitest failed to find the runner" while a `dist/` folder from `ng build` exists
in the app folder: delete `dist/` first.

Only the services a feature needs can be started, e.g. the PSP Dashboard:
`docker compose up -d client-db eureka-server client-service psp-gateway psp-dashboard`.

## How HTTPS works here

- Every Spring Boot service listens **only** on HTTPS (`server.ssl.bundle: sep`). The keystore
  (`certs/out/<service>/<service>.p12`) is the service's identity, the truststore (`certs/out/truststore.p12`)
  contains only our CA, so every service trusts every other one and nothing else.
- The gateways are the entry points from outside. They terminate TLS and open a new TLS connection to the service.
  `psp-gateway` finds services through Eureka (`lb://...`); instances register their **secure** port, so the
  gateway calls them over `https://`.
- Service-to-service calls go directly (not through a gateway), also over HTTPS: inject the auto-configured
  `RestClient.Builder` – it trusts only our CA (`spring.http.clients.ssl.bundle: sep`).
  **Public APIs** (PayPal sandbox, blockchain APIs, exchange rates) use public CAs: create a separate client with
  `RestClient.create()` / `RestClient.builder()` (JDK default trust store), not the injected builder.
- Eureka registration uses its own TLS settings (`eureka.client.tls.*`, including `key-password`).
- **mTLS PSP → bank:** `bank-service` accepts `/api/psp/**` only with a client certificate whose CN is
  `card-plugin` or `qr-plugin` (`bank-service/.../config/SecurityConfig.java`).
- RabbitMQ accepts only AMQPS (5671). nginx serves the frontends over TLS and verifies the backend certificate.
- Each container mounts only its own key and the truststore (`certs/out/<service>`), read-only.
- Running on 2 machines: all machines must use the same CA (copy `certs/out/ca/` privately, never via git)
  and add the machine IPs to `EXTRA_SANS` in `.env` before running `generate-certs.sh`.

## Logging (ELK)

All services log JSON in the Elastic Common Schema (`LOGGING_STRUCTURED_FORMAT_CONSOLE=ecs` in Docker).
With the `logging` profile, Filebeat ships the logs of every container labelled `sep_logging: ecs` to
Elasticsearch over TLS. Kibana: https://localhost:5601, user `elastic`, password `ELASTIC_PASSWORD` from `.env`;
create a data view for `filebeat-*` and filter by `service.name`.
`elasticsearch-init` is a one-shot container (sets the `kibana_system` password): `Exited (0)` is its normal state.

Rules for everyone (PCI DSS 3 and 10):
- **Never log** PAN, CVV, passwords, API keys, HMAC secrets or tokens.
- Security relevant events (logins, failed logins, admin actions, payment method changes, transaction status
  changes) go through a logger named `AUDIT` with ECS fields such as `event.action`, `event.outcome`,
  `user.id`, `transaction.id`.

## Conventions

- **Everything in English**: code, tables, columns, entities, comments, docs.
- Package per feature: `com.sep.<service>.<feature>` (e.g. `com.sep.parkingservice.session`).
- Databases are **not code-first**: the schema is created by Flyway SQL migrations
  (`src/main/resources/db/migration/V1__init.sql`) when the service starts, and Hibernate only validates that the
  entities match it (`ddl-auto: validate`). Change the schema only with a new migration (`V2__...sql`);
  never edit a migration that was already pushed. Test data lives in `db/seed/` (see above).
- No secrets in git: passwords live in `.env`, keys in `certs/out/` (both ignored).
- The `PingController` classes and `/api/**/ping` routes are Phase 0 connectivity checks – remove them
  once a service has real endpoints.
