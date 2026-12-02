-- transaction-db: PSP transactions, their history, outbox events and method specific details

CREATE TABLE payment_transaction
(
    id                    BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    public_id             UUID           NOT NULL UNIQUE, -- used in checkout URLs instead of the sequential id
    merchant_id           VARCHAR(50)    NOT NULL,        -- MERCHANT_ID (merchant.merchant_id in client-db)
    merchant_order_id     VARCHAR(100)   NOT NULL,
    merchant_timestamp    TIMESTAMPTZ    NOT NULL,
    amount                NUMERIC(12, 2) NOT NULL CHECK (amount > 0),
    currency              VARCHAR(3)     NOT NULL CHECK (currency ~ '^[A-Z]{3}$'),
    payment_method        VARCHAR(30),                    -- chosen by the buyer on the checkout page
    status                VARCHAR(30)    NOT NULL,
    stan                  BIGINT UNIQUE,                  -- System Trace Audit Number (bank payments)
    psp_timestamp         TIMESTAMPTZ,
    payment_id            VARCHAR(100),                   -- PAYMENT_ID returned by the bank
    global_transaction_id VARCHAR(100),
    acquirer_timestamp    TIMESTAMPTZ,
    expires_at            TIMESTAMPTZ    NOT NULL,        -- abandoned payments expire (spec case 3)
    version               INT            NOT NULL DEFAULT 0,
    -- idempotency: the same MERCHANT_ORDER_ID of a merchant is always the same transaction (spec case 4)
    CONSTRAINT uq_transaction_merchant_order UNIQUE (merchant_id, merchant_order_id)
);
CREATE INDEX idx_transaction_status_expires ON payment_transaction (status, expires_at);

CREATE TABLE transaction_history
(
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    transaction_id BIGINT      NOT NULL REFERENCES payment_transaction (id),
    status         VARCHAR(30) NOT NULL,
    changed_at     TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_transaction_history_transaction ON transaction_history (transaction_id);

-- Transactional outbox: status events are stored with the status change and published to RabbitMQ afterwards
CREATE TABLE outbox_event
(
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    transaction_id BIGINT  NOT NULL REFERENCES payment_transaction (id),
    payload        JSONB   NOT NULL,
    sent           BOOLEAN NOT NULL DEFAULT FALSE
);
CREATE INDEX idx_outbox_unsent ON outbox_event (id) WHERE sent = FALSE;

CREATE TABLE paypal_details
(
    transaction_id  BIGINT PRIMARY KEY REFERENCES payment_transaction (id),
    paypal_order_id VARCHAR(100) NOT NULL UNIQUE,
    capture_id      VARCHAR(100) -- needed for refunds
);

CREATE TABLE crypto_details
(
    transaction_id BIGINT PRIMARY KEY REFERENCES payment_transaction (id),
    currency       VARCHAR(10)    NOT NULL, -- BTC, ETH
    address        VARCHAR(128)   NOT NULL UNIQUE,
    crypto_amount  NUMERIC(24, 8) NOT NULL CHECK (crypto_amount > 0),
    valid_until    TIMESTAMPTZ    NOT NULL,
    tx_hash        VARCHAR(128)
);
