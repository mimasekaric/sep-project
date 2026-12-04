-- PCI DSS 8.3.4: lock the account after repeated failed logins

ALTER TABLE app_user
    ADD COLUMN failed_login_attempts INT NOT NULL DEFAULT 0 CHECK (failed_login_attempts >= 0),
    ADD COLUMN locked_until          TIMESTAMPTZ; -- NULL = not locked
