-- Development seed data for client-db (NOT a schema migration).
-- Runs after the migrations in db/migration and only when db/seed is in spring.flyway.locations (the default).
-- Idempotent: fixed ids + ON CONFLICT DO NOTHING, so a re-run never duplicates rows.
--
-- Dashboard users: every password is Password123! (BCrypt). Users 3-5 must change it at the first login (spec).
-- API keys (dev only; stored as SHA-256 hex, the key itself is sent in the request):
--   Online Parking dev-api-key-parking · Demo Web Shop dev-api-key-webshop · City Garages dev-api-key-garages
--   Book Store dev-api-key-books · Event Tickets dev-api-key-tickets
-- HMAC secrets are readable here (the merchant side needs them: Online Parking dev-hmac-secret-parking, ...);
-- client-service encrypts them at startup (PlainSecretEncryptor).
-- The webhook / redirect URLs are placeholders until the parking endpoints exist.

CREATE EXTENSION IF NOT EXISTS pgcrypto;

INSERT INTO client (id, name, api_key_hash, hmac_secret_enc, webhook_url, success_url, failed_url, error_url)
    OVERRIDING SYSTEM VALUE
VALUES (1, 'Online Parking', encode(sha256(convert_to('dev-api-key-parking', 'UTF8')), 'hex'),
        'dev-hmac-secret-parking',
        'https://parking-gateway:8080/api/psp-webhook/payments',
        'https://localhost:4200/payment/success',
        'https://localhost:4200/payment/failed',
        'https://localhost:4200/payment/error'),
       (2, 'Demo Web Shop', encode(sha256(convert_to('dev-api-key-webshop', 'UTF8')), 'hex'),
        'dev-hmac-secret-webshop',
        'https://webshop.example.com/api/payments/webhook',
        'https://webshop.example.com/payment/success',
        'https://webshop.example.com/payment/failed',
        'https://webshop.example.com/payment/error'),
       (3, 'City Garages', encode(sha256(convert_to('dev-api-key-garages', 'UTF8')), 'hex'),
        'dev-hmac-secret-garages',
        'https://garages.example.com/api/payments/webhook',
        'https://garages.example.com/payment/success',
        'https://garages.example.com/payment/failed',
        'https://garages.example.com/payment/error'),
       (4, 'Book Store', encode(sha256(convert_to('dev-api-key-books', 'UTF8')), 'hex'),
        'dev-hmac-secret-books',
        'https://books.example.com/api/payments/webhook',
        'https://books.example.com/payment/success',
        'https://books.example.com/payment/failed',
        'https://books.example.com/payment/error'),
       (5, 'Event Tickets', encode(sha256(convert_to('dev-api-key-tickets', 'UTF8')), 'hex'),
        'dev-hmac-secret-tickets',
        'https://tickets.example.com/api/payments/webhook',
        'https://tickets.example.com/payment/success',
        'https://tickets.example.com/payment/failed',
        'https://tickets.example.com/payment/error')
ON CONFLICT DO NOTHING;

INSERT INTO psp_user (id, client_id, username, password_hash, role, must_change_password)
    OVERRIDING SYSTEM VALUE
VALUES (1, NULL, 'admin', crypt('Password123!', gen_salt('bf', 10)), 'SUPER_ADMIN', FALSE),
       (2, 1, 'parking-admin', crypt('Password123!', gen_salt('bf', 10)), 'CLIENT', FALSE),
       (3, 2, 'webshop-admin', crypt('Password123!', gen_salt('bf', 10)), 'CLIENT', TRUE),
       (4, 3, 'garages-admin', crypt('Password123!', gen_salt('bf', 10)), 'CLIENT', TRUE),
       (5, 4, 'books-admin', crypt('Password123!', gen_salt('bf', 10)), 'CLIENT', TRUE)
ON CONFLICT DO NOTHING;

-- City Garages serves two merchants (a client with several merchants, spec "loosely coupled")
INSERT INTO merchant (id, client_id, merchant_id, name)
    OVERRIDING SYSTEM VALUE
VALUES (1, 1, 'PARKING-001', 'Online Parking'),
       (2, 2, 'WEBSHOP-001', 'Demo Web Shop'),
       (3, 3, 'GARAGE-001', 'City Garage North'),
       (4, 3, 'GARAGE-002', 'City Garage South'),
       (5, 4, 'BOOKS-001', 'Book Store')
ON CONFLICT DO NOTHING;

INSERT INTO merchant_payment_method (merchant_id, payment_method_id, active)
SELECT m.merchant_id, pm.id, m.active
FROM (VALUES ('PARKING-001', 'CARD', TRUE),
             ('PARKING-001', 'QR', TRUE),
             ('PARKING-001', 'PAYPAL', TRUE),
             ('PARKING-001', 'CRYPTO', TRUE),
             ('WEBSHOP-001', 'CARD', TRUE),
             ('WEBSHOP-001', 'PAYPAL', TRUE),
             ('GARAGE-001', 'PAYPAL', TRUE),
             ('GARAGE-002', 'PAYPAL', TRUE),
             ('GARAGE-002', 'CRYPTO', FALSE),
             ('BOOKS-001', 'CRYPTO', TRUE))
         AS m(merchant_id, code, active)
         JOIN payment_method pm ON pm.code = m.code
ON CONFLICT DO NOTHING;

-- Method settings (fields are defined in V3__payment_method_fields.sql).
-- CARD / QR: the MERCHANT_ID agreed with the acquirer bank (spec Table 2), see bank-db merchant.
-- The PayPal e-mail and the crypto wallet are placeholders for the PayPal sandbox and the testnet.
INSERT INTO merchant_method_config (merchant_id, payment_method_id, field_id, field_value)
SELECT v.merchant_id, f.payment_method_id, f.id, v.field_value
FROM (VALUES ('PARKING-001', 'CARD', 'bankMerchantId', 'ACQ-100001'),
             ('PARKING-001', 'QR', 'bankMerchantId', 'ACQ-100001'),
             ('PARKING-001', 'PAYPAL', 'payeeEmail', 'parking-merchant@example.com'),
             ('PARKING-001', 'CRYPTO', 'wallet', 'REPLACE-WITH-TESTNET-ADDRESS'),
             ('WEBSHOP-001', 'CARD', 'bankMerchantId', 'ACQ-100002'),
             ('WEBSHOP-001', 'PAYPAL', 'payeeEmail', 'webshop-merchant@example.com'),
             ('GARAGE-001', 'PAYPAL', 'payeeEmail', 'garage-north@example.com'),
             ('GARAGE-002', 'PAYPAL', 'payeeEmail', 'garage-south@example.com'),
             ('GARAGE-002', 'CRYPTO', 'wallet', 'REPLACE-WITH-TESTNET-ADDRESS'),
             ('BOOKS-001', 'CRYPTO', 'wallet', 'REPLACE-WITH-TESTNET-ADDRESS'))
         AS v(merchant_id, code, field_key, field_value)
         JOIN payment_method pm ON pm.code = v.code
         JOIN payment_method_field f ON f.payment_method_id = pm.id AND f.field_key = v.field_key
ON CONFLICT DO NOTHING;

SELECT setval(pg_get_serial_sequence('client', 'id'), (SELECT max(id) FROM client));
SELECT setval(pg_get_serial_sequence('psp_user', 'id'), (SELECT max(id) FROM psp_user));
SELECT setval(pg_get_serial_sequence('merchant', 'id'), (SELECT max(id) FROM merchant));
