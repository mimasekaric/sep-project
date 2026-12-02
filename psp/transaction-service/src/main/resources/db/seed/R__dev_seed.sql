-- Development seed data for transaction-db (NOT a schema migration).
-- Runs after the migrations in db/migration and only when db/seed is in spring.flyway.locations (the default).
-- Idempotent: fixed ids + ON CONFLICT DO NOTHING, so a re-run never duplicates rows.
--
-- One transaction per seeded parking order (parking-db parking_order, same merchant_order_id).
-- CARD / QR transactions match bank-db payment rows through MERCHANT_ID + STAN, payment_id and global_transaction_id.
-- Placeholders (paypal ids, crypto address and tx hash) are not real sandbox / testnet values.

INSERT INTO payment_transaction (id, public_id, merchant_id, merchant_order_id, merchant_timestamp, amount, currency,
                                 payment_method, status, stan, psp_timestamp, payment_id, global_transaction_id,
                                 acquirer_timestamp, expires_at, version)
    OVERRIDING SYSTEM VALUE
VALUES (1, '10000000-0000-4000-8000-000000000001', 'PARKING-001', '00000000-0000-4000-8000-000000000001',
        now() - INTERVAL '3 hours 2 minutes', 100.00, 'RSD', 'CARD', 'SUCCESS', 100001,
        now() - INTERVAL '3 hours 1 minute', '20000000-0000-4000-8000-000000000001', 'GTX-SEED-000001',
        now() - INTERVAL '3 hours', now() - INTERVAL '2 hours 47 minutes', 2),
       (2, '10000000-0000-4000-8000-000000000002', 'PARKING-001', '00000000-0000-4000-8000-000000000002',
        now() - INTERVAL '22 minutes', 80.00, 'RSD', 'QR', 'SUCCESS', 100002,
        now() - INTERVAL '21 minutes', '20000000-0000-4000-8000-000000000002', 'GTX-SEED-000002',
        now() - INTERVAL '20 minutes', now() - INTERVAL '7 minutes', 2),
       (3, '10000000-0000-4000-8000-000000000003', 'PARKING-001', '00000000-0000-4000-8000-000000000003',
        now() - INTERVAL '62 minutes', 120.00, 'RSD', 'CARD', 'SUCCESS', 100003,
        now() - INTERVAL '61 minutes', '20000000-0000-4000-8000-000000000003', 'GTX-SEED-000003',
        now() - INTERVAL '60 minutes', now() - INTERVAL '47 minutes', 2),
       (4, '10000000-0000-4000-8000-000000000004', 'PARKING-001', '00000000-0000-4000-8000-000000000004',
        now() - INTERVAL '10 minutes', 60.00, 'RSD', 'PAYPAL', 'SUCCESS', NULL,
        now() - INTERVAL '9 minutes', NULL, NULL,
        NULL, now() + INTERVAL '5 minutes', 2),
       (5, '10000000-0000-4000-8000-000000000005', 'PARKING-001', '00000000-0000-4000-8000-000000000005',
        now() - INTERVAL '1 day 2 minutes', 150.00, 'RSD', 'CARD', 'SUCCESS', 100004,
        now() - INTERVAL '1 day 1 minute', '20000000-0000-4000-8000-000000000004', 'GTX-SEED-000004',
        now() - INTERVAL '1 day', now() - INTERVAL '1 day' + INTERVAL '13 minutes', 2),
       (6, '10000000-0000-4000-8000-000000000006', 'PARKING-001', '00000000-0000-4000-8000-000000000006',
        now() - INTERVAL '3 days 30 minutes', 72.00, 'EUR', 'CRYPTO', 'SUCCESS', NULL,
        now() - INTERVAL '3 days 29 minutes', NULL, NULL,
        NULL, now() - INTERVAL '3 days 15 minutes', 2),
       (7, '10000000-0000-4000-8000-000000000007', 'PARKING-001', '00000000-0000-4000-8000-000000000007',
        now() - INTERVAL '5 hours', 50.00, 'RSD', 'CARD', 'FAILED', 100005,
        now() - INTERVAL '4 hours 59 minutes', '20000000-0000-4000-8000-000000000005', 'GTX-SEED-000005',
        now() - INTERVAL '4 hours 58 minutes', now() - INTERVAL '4 hours 45 minutes', 2)
ON CONFLICT DO NOTHING;

-- CREATED (init from the merchant) -> PENDING (method chosen) -> final status, for every transaction
INSERT INTO transaction_history (id, transaction_id, status, changed_at)
    OVERRIDING SYSTEM VALUE
SELECT 3 * (t.id - 1) + s.step,
       t.id,
       CASE s.step WHEN 1 THEN 'CREATED' WHEN 2 THEN 'PENDING' ELSE t.status END,
       CASE s.step
           WHEN 1 THEN t.merchant_timestamp
           WHEN 2 THEN t.psp_timestamp
           ELSE coalesce(t.acquirer_timestamp, t.psp_timestamp + INTERVAL '1 minute') END
FROM payment_transaction t
         CROSS JOIN (VALUES (1), (2), (3)) AS s(step)
WHERE t.id BETWEEN 1 AND 7
ON CONFLICT DO NOTHING;

-- Final status events, already delivered to the merchant (sent = TRUE)
INSERT INTO outbox_event (id, transaction_id, payload, sent)
    OVERRIDING SYSTEM VALUE
SELECT t.id,
       t.id,
       jsonb_build_object('merchantId', t.merchant_id,
                          'merchantOrderId', t.merchant_order_id,
                          'status', t.status,
                          'amount', t.amount,
                          'currency', t.currency,
                          'paymentMethod', t.payment_method,
                          'globalTransactionId', t.global_transaction_id),
       TRUE
FROM payment_transaction t
WHERE t.id BETWEEN 1 AND 7
ON CONFLICT DO NOTHING;

INSERT INTO paypal_details (transaction_id, paypal_order_id, capture_id)
VALUES (4, 'SEED-PAYPAL-ORDER-0001', 'SEED-PAYPAL-CAPTURE-0001')
ON CONFLICT DO NOTHING;

INSERT INTO crypto_details (transaction_id, currency, address, crypto_amount, valid_until, tx_hash)
VALUES (6, 'BTC', 'SEED-TESTNET-ADDRESS-0001', 0.00085000, now() - INTERVAL '3 days 15 minutes',
        'SEED-TX-HASH-0001')
ON CONFLICT DO NOTHING;

SELECT setval(pg_get_serial_sequence('payment_transaction', 'id'), (SELECT max(id) FROM payment_transaction));
SELECT setval(pg_get_serial_sequence('transaction_history', 'id'), (SELECT max(id) FROM transaction_history));
SELECT setval(pg_get_serial_sequence('outbox_event', 'id'), (SELECT max(id) FROM outbox_event));
