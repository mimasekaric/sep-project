-- bank-db: the acquirer bank (all buyers and the merchant have accounts in this bank - spec note)

CREATE TABLE bank_customer
(
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name          VARCHAR(100) NOT NULL,
    username      VARCHAR(100) NOT NULL UNIQUE, -- login for the mobile banking app
    password_hash VARCHAR(255) NOT NULL
);

CREATE TABLE account
(
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    customer_id    BIGINT         NOT NULL REFERENCES bank_customer (id),
    account_number VARCHAR(30)    NOT NULL UNIQUE,
    balance        NUMERIC(14, 2) NOT NULL DEFAULT 0,
    currency       VARCHAR(3)     NOT NULL CHECK (currency ~ '^[A-Z]{3}$')
);
CREATE INDEX idx_account_customer ON account (customer_id);

-- PCI DSS 3: the PAN is never stored, only a keyed hash (HMAC) used to find the card
CREATE TABLE card
(
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    account_id  BIGINT       NOT NULL REFERENCES account (id),
    pan_hash    VARCHAR(255) NOT NULL UNIQUE,
    holder_name VARCHAR(100) NOT NULL,
    expiry_date VARCHAR(5)   NOT NULL CHECK (expiry_date ~ '^(0[1-9]|1[0-2])/[0-9]{2}$'), -- MM/YY
    cvv_hash    VARCHAR(255) NOT NULL
);
CREATE INDEX idx_card_account ON card (account_id);

CREATE TABLE merchant
(
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    merchant_id VARCHAR(50) NOT NULL UNIQUE, -- MERCHANT_ID agreed between the bank and the PSP (Table 2)
    account_id  BIGINT      NOT NULL REFERENCES account (id)
);

-- One payment per PAYMENT_URL / QR code: single attempt, limited validity (expires_at)
CREATE TABLE payment
(
    payment_id            UUID PRIMARY KEY,
    merchant_id           VARCHAR(50)    NOT NULL REFERENCES merchant (merchant_id),
    stan                  BIGINT         NOT NULL,
    psp_timestamp         TIMESTAMPTZ    NOT NULL,
    amount                NUMERIC(12, 2) NOT NULL CHECK (amount > 0),
    currency              VARCHAR(3)     NOT NULL CHECK (currency ~ '^[A-Z]{3}$'),
    amount_rsd            NUMERIC(14, 2),          -- QR (IPS) payments: amount converted to RSD
    method                VARCHAR(10)    NOT NULL, -- CARD, QR
    status                VARCHAR(30)    NOT NULL,
    global_transaction_id VARCHAR(100) UNIQUE,
    acquirer_timestamp    TIMESTAMPTZ,
    expires_at            TIMESTAMPTZ    NOT NULL,
    payer_account_id      BIGINT REFERENCES account (id),
    -- a repeated request of the PSP (same MERCHANT_ID + STAN) never creates a second payment
    CONSTRAINT uq_payment_merchant_stan UNIQUE (merchant_id, stan)
);
CREATE INDEX idx_payment_status_expires ON payment (status, expires_at);

CREATE TABLE exchange_rate
(
    currency  VARCHAR(3)     NOT NULL,
    rate_date DATE           NOT NULL,
    rate      NUMERIC(12, 6) NOT NULL CHECK (rate > 0), -- RSD for 1 unit of currency
    PRIMARY KEY (currency, rate_date)
);
