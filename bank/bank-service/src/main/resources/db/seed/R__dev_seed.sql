-- Development seed data for bank-db (NOT a schema migration).
-- Runs after the migrations in db/migration and only when db/seed is in spring.flyway.locations (the default).
-- Idempotent: fixed ids + ON CONFLICT DO NOTHING, so a re-run never duplicates rows.
--
-- Customers log in (mobile banking app) with password Password123! (BCrypt).
-- Account numbers are 18-digit IPS numbers with a valid mod-97 control number.
-- Cards: the PAN is never stored. pan_hash = lowercase hex HMAC-SHA256(PAN digits, PAN_HMAC_KEY from .env),
-- cvv_hash = BCrypt. bank-service must compute the PAN hash the same way to find a card.
--
--   PAN                 holder            expiry  CVV  account                 note
--   4242424242424242    MARKO MARKOVIC    12/28   123  265000100000000196
--   5555555555554444    JELENA JOVANOVIC  06/29   456  265000100000000293
--   4111111111111111    PETAR PETROVIC    03/27   789  265000100000000390
--   5200828282828210    ANA ANIC          09/28   321  265000100000000487      balance 100 RSD (insufficient funds)
--   4000056655665556    STEFAN ILIC       01/25   654  265000100000000584      expired card
--
-- Balances are starting values; they are not reduced by the seeded payments below.

CREATE EXTENSION IF NOT EXISTS pgcrypto;

INSERT INTO bank_customer (id, name, username, password_hash)
    OVERRIDING SYSTEM VALUE
VALUES (1, 'Marko Markovic', 'marko', crypt('Password123!', gen_salt('bf', 10))),
       (2, 'Jelena Jovanovic', 'jelena', crypt('Password123!', gen_salt('bf', 10))),
       (3, 'Petar Petrovic', 'petar', crypt('Password123!', gen_salt('bf', 10))),
       (4, 'Ana Anic', 'ana', crypt('Password123!', gen_salt('bf', 10))),
       (5, 'Stefan Ilic', 'stefan', crypt('Password123!', gen_salt('bf', 10))),
       (6, 'Online Parking d.o.o.', 'online-parking', crypt('Password123!', gen_salt('bf', 10))),
       (7, 'Demo Web Shop d.o.o.', 'demo-webshop', crypt('Password123!', gen_salt('bf', 10)))
ON CONFLICT DO NOTHING;

INSERT INTO account (id, customer_id, account_number, balance, currency)
    OVERRIDING SYSTEM VALUE
VALUES (1, 1, '265000100000000196', 50000.00, 'RSD'),
       (2, 2, '265000100000000293', 50000.00, 'RSD'),
       (3, 3, '265000100000000390', 50000.00, 'RSD'),
       (4, 4, '265000100000000487', 100.00, 'RSD'),
       (5, 5, '265000100000000584', 50000.00, 'RSD'),
       (6, 6, '265000100000000681', 0.00, 'RSD'),
       (7, 7, '265000100000000778', 0.00, 'RSD')
ON CONFLICT DO NOTHING;

INSERT INTO card (id, account_id, pan_hash, holder_name, expiry_date, cvv_hash)
    OVERRIDING SYSTEM VALUE
VALUES (1, 1, encode(hmac('4242424242424242', '${pan_hmac_key}', 'sha256'), 'hex'), 'MARKO MARKOVIC', '12/28',
        crypt('123', gen_salt('bf', 10))),
       (2, 2, encode(hmac('5555555555554444', '${pan_hmac_key}', 'sha256'), 'hex'), 'JELENA JOVANOVIC', '06/29',
        crypt('456', gen_salt('bf', 10))),
       (3, 3, encode(hmac('4111111111111111', '${pan_hmac_key}', 'sha256'), 'hex'), 'PETAR PETROVIC', '03/27',
        crypt('789', gen_salt('bf', 10))),
       (4, 4, encode(hmac('5200828282828210', '${pan_hmac_key}', 'sha256'), 'hex'), 'ANA ANIC', '09/28',
        crypt('321', gen_salt('bf', 10))),
       (5, 5, encode(hmac('4000056655665556', '${pan_hmac_key}', 'sha256'), 'hex'), 'STEFAN ILIC', '01/25',
        crypt('654', gen_salt('bf', 10)))
ON CONFLICT DO NOTHING;

-- MERCHANT_ID the PSP uses towards this bank (spec Table 2); client-db merchant_payment_method config points here
INSERT INTO merchant (id, merchant_id, account_id)
    OVERRIDING SYSTEM VALUE
VALUES (1, 'ACQ-100001', 6), -- Online Parking (PSP merchant PARKING-001)
       (2, 'ACQ-100002', 7)  -- Demo Web Shop (PSP merchant WEBSHOP-001)
ON CONFLICT DO NOTHING;

-- Same STAN, payment_id and global_transaction_id as the seeded PSP transactions (transaction-db)
INSERT INTO payment (payment_id, merchant_id, stan, psp_timestamp, amount, currency, amount_rsd, method, status,
                     global_transaction_id, acquirer_timestamp, expires_at, payer_account_id)
VALUES ('20000000-0000-4000-8000-000000000001', 'ACQ-100001', 100001, now() - INTERVAL '3 hours 1 minute',
        100.00, 'RSD', NULL, 'CARD', 'RESERVED', 'GTX-SEED-000001', now() - INTERVAL '3 hours',
        now() - INTERVAL '2 hours 46 minutes', 1),
       ('20000000-0000-4000-8000-000000000002', 'ACQ-100001', 100002, now() - INTERVAL '21 minutes',
        80.00, 'RSD', 80.00, 'QR', 'RESERVED', 'GTX-SEED-000002', now() - INTERVAL '20 minutes',
        now() - INTERVAL '6 minutes', 2),
       ('20000000-0000-4000-8000-000000000003', 'ACQ-100001', 100003, now() - INTERVAL '61 minutes',
        120.00, 'RSD', NULL, 'CARD', 'RESERVED', 'GTX-SEED-000003', now() - INTERVAL '60 minutes',
        now() - INTERVAL '46 minutes', 3),
       ('20000000-0000-4000-8000-000000000004', 'ACQ-100001', 100004, now() - INTERVAL '1 day 1 minute',
        150.00, 'RSD', NULL, 'CARD', 'RESERVED', 'GTX-SEED-000004', now() - INTERVAL '1 day',
        now() - INTERVAL '1 day' + INTERVAL '14 minutes', 1),
       ('20000000-0000-4000-8000-000000000005', 'ACQ-100001', 100005, now() - INTERVAL '4 hours 59 minutes',
        50.00, 'RSD', NULL, 'CARD', 'DECLINED', 'GTX-SEED-000005', now() - INTERVAL '4 hours 58 minutes',
        now() - INTERVAL '4 hours 44 minutes', 5)
ON CONFLICT DO NOTHING;

-- RSD for 1 unit of the currency (approximate, for development; the real rate comes from an exchange rate API)
INSERT INTO exchange_rate (currency, rate_date, rate)
VALUES ('EUR', CURRENT_DATE, 117.200000),
       ('USD', CURRENT_DATE, 101.500000),
       ('CHF', CURRENT_DATE, 125.100000),
       ('GBP', CURRENT_DATE, 136.400000),
       ('BAM', CURRENT_DATE, 59.920000)
ON CONFLICT DO NOTHING;

SELECT setval(pg_get_serial_sequence('bank_customer', 'id'), (SELECT max(id) FROM bank_customer));
SELECT setval(pg_get_serial_sequence('account', 'id'), (SELECT max(id) FROM account));
SELECT setval(pg_get_serial_sequence('card', 'id'), (SELECT max(id) FROM card));
SELECT setval(pg_get_serial_sequence('merchant', 'id'), (SELECT max(id) FROM merchant));
