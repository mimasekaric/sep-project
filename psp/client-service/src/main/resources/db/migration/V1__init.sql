-- client-db: PSP clients (e.g. the parking system), their merchants, payment methods and dashboard users

CREATE TABLE client
(
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name            VARCHAR(100) NOT NULL UNIQUE,
    api_key_hash    VARCHAR(255) NOT NULL,  -- the API key itself is shown only once
    hmac_secret_enc VARCHAR(512) NOT NULL,  -- encrypted: needed in clear to sign webhooks
    -- pre-agreed URLs (spec Table 1, note b) - not sent with every request
    webhook_url     VARCHAR(500) NOT NULL,
    success_url     VARCHAR(500) NOT NULL,
    failed_url      VARCHAR(500) NOT NULL,
    error_url       VARCHAR(500) NOT NULL
);

-- Users of the PSP Dashboard: super admin (no client) or a client's administrator
CREATE TABLE psp_user
(
    id                    BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    client_id             BIGINT REFERENCES client (id),
    username              VARCHAR(100) NOT NULL UNIQUE,
    password_hash         VARCHAR(255) NOT NULL,
    role                  VARCHAR(20)  NOT NULL, -- SUPER_ADMIN, CLIENT
    mfa_secret_enc        VARCHAR(512),          -- TOTP secret (Authenticator app), NULL until MFA is set up
    must_change_password  BOOLEAN      NOT NULL DEFAULT TRUE,
    failed_login_attempts INT          NOT NULL DEFAULT 0,  -- PCI DSS 8.3.4: lock after repeated failures
    locked_until          TIMESTAMPTZ,
    CONSTRAINT chk_psp_user_role_client CHECK (
        (role = 'SUPER_ADMIN' AND client_id IS NULL) OR (role = 'CLIENT' AND client_id IS NOT NULL))
);

-- A client can serve one or more merchants (spec: from a single web shop to marketplaces)
CREATE TABLE merchant
(
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    client_id   BIGINT       NOT NULL REFERENCES client (id),
    merchant_id VARCHAR(50)  NOT NULL UNIQUE, -- MERCHANT_ID from the specification (Table 1)
    name        VARCHAR(100) NOT NULL
);
CREATE INDEX idx_merchant_client ON merchant (client_id);

-- One row per payment plug-in
CREATE TABLE payment_method
(
    id   BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    code VARCHAR(30) NOT NULL UNIQUE
);
INSERT INTO payment_method (code)
VALUES ('CARD'), ('QR'), ('PAYPAL'), ('CRYPTO');

-- Payment methods a merchant is subscribed to (at least one must stay active - enforced in the service)
CREATE TABLE merchant_payment_method
(
    merchant_id       VARCHAR(50) NOT NULL REFERENCES merchant (merchant_id),
    payment_method_id BIGINT      NOT NULL REFERENCES payment_method (id),
    active            BOOLEAN     NOT NULL DEFAULT TRUE,
    config_enc        TEXT, -- encrypted method settings (bank MERCHANT_ID, PayPal account, wallet, ...)
    PRIMARY KEY (merchant_id, payment_method_id)
);
