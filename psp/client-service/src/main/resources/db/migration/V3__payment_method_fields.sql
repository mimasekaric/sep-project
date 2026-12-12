-- Settings of payment methods as rows instead of a JSON column.
-- payment_method_field: the fields a method needs (defined by the super admin in the PSP Dashboard).
-- merchant_method_config: the value of each field for a merchant subscribed to the method.

CREATE TABLE payment_method_field
(
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    payment_method_id BIGINT       NOT NULL REFERENCES payment_method (id) ON DELETE CASCADE,
    field_key         VARCHAR(50)  NOT NULL CHECK (field_key ~ '^[a-zA-Z][a-zA-Z0-9_]*$'), -- name used by the plug-in
    label             VARCHAR(100) NOT NULL,                                               -- shown in the Dashboard
    required          BOOLEAN      NOT NULL DEFAULT FALSE,
    secret            BOOLEAN      NOT NULL DEFAULT FALSE, -- value stored encrypted and never shown again
    CONSTRAINT uq_field_key UNIQUE (payment_method_id, field_key),
    CONSTRAINT uq_field_method UNIQUE (id, payment_method_id) -- target of the composite foreign key below
);

CREATE TABLE merchant_method_config
(
    merchant_id       VARCHAR(50)  NOT NULL,
    payment_method_id BIGINT       NOT NULL,
    field_id          BIGINT       NOT NULL,
    field_value       TEXT         NOT NULL, -- plain text, or v1:... (AES-GCM) for secret fields
    PRIMARY KEY (merchant_id, field_id),
    -- a value exists only for a method the merchant is subscribed to ...
    FOREIGN KEY (merchant_id, payment_method_id)
        REFERENCES merchant_payment_method (merchant_id, payment_method_id) ON DELETE CASCADE,
    -- ... and only for a field of that same method
    FOREIGN KEY (field_id, payment_method_id)
        REFERENCES payment_method_field (id, payment_method_id) ON DELETE CASCADE
);

-- Fields of the built-in plug-ins (docs/api/payment-contracts.md)
INSERT INTO payment_method_field (payment_method_id, field_key, label, required)
SELECT pm.id, f.field_key, f.label, TRUE
FROM (VALUES ('CARD', 'bankMerchantId', 'Bank merchant ID'),
             ('QR', 'bankMerchantId', 'Bank merchant ID'),
             ('PAYPAL', 'payeeEmail', 'PayPal e-mail'),
             ('CRYPTO', 'wallet', 'Wallet address'))
         AS f(code, field_key, label)
         JOIN payment_method pm ON pm.code = f.code;

-- Existing settings: one row per key of the old JSON object that matches a field
INSERT INTO merchant_method_config (merchant_id, payment_method_id, field_id, field_value)
SELECT mpm.merchant_id, mpm.payment_method_id, f.id, j.value
FROM merchant_payment_method mpm
         CROSS JOIN LATERAL jsonb_each_text(mpm.config_enc::jsonb) AS j(key, value)
         JOIN payment_method_field f ON f.payment_method_id = mpm.payment_method_id AND f.field_key = j.key
WHERE mpm.config_enc IS NOT NULL
  AND j.value <> '';

ALTER TABLE merchant_payment_method
    DROP COLUMN config_enc;
