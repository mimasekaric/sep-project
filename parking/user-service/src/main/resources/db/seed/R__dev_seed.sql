-- Development seed data for user-db (NOT a schema migration).
-- Runs after the migrations in db/migration and only when db/seed is in spring.flyway.locations (the default).
-- Idempotent: fixed ids + ON CONFLICT DO NOTHING, so a re-run never duplicates rows.
-- Every user's password is: Password123!   (BCrypt, compatible with Spring's BCryptPasswordEncoder)

CREATE EXTENSION IF NOT EXISTS pgcrypto;

INSERT INTO app_user (id, email, password_hash, first_name, last_name, minutes_before_expiry)
    OVERRIDING SYSTEM VALUE
VALUES (1, 'marko.markovic@example.com', crypt('Password123!', gen_salt('bf', 10)), 'Marko', 'Markovic', 5),
       (2, 'jelena.jovanovic@example.com', crypt('Password123!', gen_salt('bf', 10)), 'Jelena', 'Jovanovic', 5),
       (3, 'petar.petrovic@example.com', crypt('Password123!', gen_salt('bf', 10)), 'Petar', 'Petrovic', 10),
       (4, 'ana.anic@example.com', crypt('Password123!', gen_salt('bf', 10)), 'Ana', 'Anic', 5),
       (5, 'stefan.ilic@example.com', crypt('Password123!', gen_salt('bf', 10)), 'Stefan', 'Ilic', 15)
ON CONFLICT DO NOTHING;

SELECT setval(pg_get_serial_sequence('app_user', 'id'), (SELECT max(id) FROM app_user));
