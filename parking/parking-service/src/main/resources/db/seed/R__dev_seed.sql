-- Development seed data for parking-db (NOT a schema migration).
-- Runs after the migrations in db/migration and only when db/seed is in spring.flyway.locations (the default).
-- Idempotent: fixed ids + ON CONFLICT DO NOTHING, so a re-run never duplicates rows.
-- Times are relative to the moment the seed runs, so sessions 2 and 3 are ACTIVE right after a fresh start.
--
-- Cross-database references (no FKs between databases):
--   vehicle.user_id                 -> user-db app_user.id (1..5)
--   parking_order.merchant_order_id -> transaction-db payment_transaction.merchant_order_id (merchant PARKING-001)

-- Zones: price list, min/max duration and extension rules (0 = extension not allowed)
-- Parking is bought in whole hours (as in Belgrade / Novi Sad), so the durations are multiples of 60 minutes.
-- DO UPDATE (not DO NOTHING) so that databases created with the old minute-based rules get the new durations.
INSERT INTO parking_zone (id, name, currency, min_duration_minutes, max_duration_minutes, max_extensions)
    OVERRIDING SYSTEM VALUE
VALUES (1, 'Zone 0 - Center', 'RSD', 60, 60, 0),
       (2, 'Zone 1 - Red', 'RSD', 60, 120, 1),
       (3, 'Zone 2 - Yellow', 'RSD', 60, 180, 2),
       (4, 'Zone 3 - Green', 'RSD', 60, 480, 3),
       (5, 'Airport Parking', 'EUR', 60, 1440, 5)
ON CONFLICT (id) DO UPDATE SET min_duration_minutes = EXCLUDED.min_duration_minutes,
                               max_duration_minutes = EXCLUDED.max_duration_minutes;

-- Tariffs also define the charging hours (outside them parking is free)
INSERT INTO tariff (id, zone_id, days, time_from, time_to, price_per_hour)
    OVERRIDING SYSTEM VALUE
VALUES (1, 1, 'MON-FRI', '07:00', '21:00', 150.00),
       (2, 1, 'SAT', '07:00', '14:00', 150.00),
       (3, 2, 'MON-SAT', '07:00', '21:00', 100.00),
       (4, 3, 'MON-SAT', '07:00', '21:00', 80.00),
       (5, 4, 'MON-FRI', '07:00', '21:00', 60.00),
       (6, 5, 'MON-SUN', '00:00', '23:59', 3.00)
ON CONFLICT DO NOTHING;

INSERT INTO vehicle (id, user_id, license_plate)
    OVERRIDING SYSTEM VALUE
VALUES (1, 1, 'BG123AB'),
       (2, 1, 'BG456CD'),
       (3, 2, 'NS789EF'),
       (4, 3, 'KG111GH'),
       (5, 5, 'BG222IJ')
ON CONFLICT DO NOTHING;

-- 1, 4, 5 expired; 2 active; 3 active and already extended once (120 + 60 min)
INSERT INTO parking_session (id, vehicle_id, zone_id, start_time, end_time, status, notification_sent, version)
    OVERRIDING SYSTEM VALUE
VALUES (1, 1, 2, now() - INTERVAL '3 hours', now() - INTERVAL '2 hours', 'EXPIRED', TRUE, 1),
       (2, 3, 3, now() - INTERVAL '20 minutes', now() + INTERVAL '40 minutes', 'ACTIVE', FALSE, 0),
       (3, 4, 4, now() - INTERVAL '1 hour', now() + INTERVAL '2 hours', 'ACTIVE', FALSE, 2),
       (4, 2, 1, now() - INTERVAL '1 day', now() - INTERVAL '23 hours', 'EXPIRED', TRUE, 1),
       (5, 5, 5, now() - INTERVAL '3 days', now() - INTERVAL '2 days', 'EXPIRED', TRUE, 1)
ON CONFLICT DO NOTHING;

INSERT INTO session_history (id, session_id, status, end_time, changed_at)
    OVERRIDING SYSTEM VALUE
VALUES (1, 1, 'ACTIVE', now() - INTERVAL '2 hours', now() - INTERVAL '3 hours'),
       (2, 1, 'EXPIRED', now() - INTERVAL '2 hours', now() - INTERVAL '2 hours'),
       (3, 2, 'ACTIVE', now() + INTERVAL '40 minutes', now() - INTERVAL '20 minutes'),
       (4, 3, 'ACTIVE', now() + INTERVAL '1 hour', now() - INTERVAL '1 hour'),
       (5, 3, 'EXTENSION_IN_PROGRESS', now() + INTERVAL '1 hour', now() - INTERVAL '10 minutes'),
       (6, 3, 'ACTIVE', now() + INTERVAL '2 hours', now() - INTERVAL '8 minutes'),
       (7, 4, 'ACTIVE', now() - INTERVAL '23 hours', now() - INTERVAL '1 day'),
       (8, 4, 'EXPIRED', now() - INTERVAL '23 hours', now() - INTERVAL '23 hours'),
       (9, 5, 'ACTIVE', now() - INTERVAL '2 days', now() - INTERVAL '3 days'),
       (10, 5, 'EXPIRED', now() - INTERVAL '2 days', now() - INTERVAL '2 days')
ON CONFLICT DO NOTHING;

-- amount = price_per_hour x duration of the zone's tariff (the locked price sent to the PSP)
-- Order 4 is the extension of session 3; order 7 failed (card declined), so it has no session.
INSERT INTO parking_order (id, merchant_order_id, vehicle_id, zone_id, session_id, type, duration_minutes,
                           amount, currency, status, global_transaction_id, created_at)
    OVERRIDING SYSTEM VALUE
VALUES (1, '00000000-0000-4000-8000-000000000001', 1, 2, 1, 'NEW', 60, 100.00, 'RSD', 'PAID',
        'GTX-SEED-000001', now() - INTERVAL '3 hours 2 minutes'),
       (2, '00000000-0000-4000-8000-000000000002', 3, 3, 2, 'NEW', 60, 80.00, 'RSD', 'PAID',
        'GTX-SEED-000002', now() - INTERVAL '22 minutes'),
       (3, '00000000-0000-4000-8000-000000000003', 4, 4, 3, 'NEW', 120, 120.00, 'RSD', 'PAID',
        'GTX-SEED-000003', now() - INTERVAL '62 minutes'),
       (4, '00000000-0000-4000-8000-000000000004', 4, 4, 3, 'EXTENSION', 60, 60.00, 'RSD', 'PAID',
        NULL, now() - INTERVAL '10 minutes'),
       (5, '00000000-0000-4000-8000-000000000005', 2, 1, 4, 'NEW', 60, 150.00, 'RSD', 'PAID',
        'GTX-SEED-000004', now() - INTERVAL '1 day 2 minutes'),
       (6, '00000000-0000-4000-8000-000000000006', 5, 5, 5, 'NEW', 1440, 72.00, 'EUR', 'PAID',
        NULL, now() - INTERVAL '3 days 30 minutes'),
       (7, '00000000-0000-4000-8000-000000000007', 5, 2, NULL, 'NEW', 30, 50.00, 'RSD', 'FAILED',
        'GTX-SEED-000005', now() - INTERVAL '5 hours')
ON CONFLICT DO NOTHING;

SELECT setval(pg_get_serial_sequence('parking_zone', 'id'), (SELECT max(id) FROM parking_zone));
SELECT setval(pg_get_serial_sequence('tariff', 'id'), (SELECT max(id) FROM tariff));
SELECT setval(pg_get_serial_sequence('vehicle', 'id'), (SELECT max(id) FROM vehicle));
SELECT setval(pg_get_serial_sequence('parking_session', 'id'), (SELECT max(id) FROM parking_session));
SELECT setval(pg_get_serial_sequence('session_history', 'id'), (SELECT max(id) FROM session_history));
SELECT setval(pg_get_serial_sequence('parking_order', 'id'), (SELECT max(id) FROM parking_order));
