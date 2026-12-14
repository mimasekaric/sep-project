-- Logins of the mobile banking app (sequence 2, step 9). The app gets a random token at login and sends it with
-- every request. Only the SHA-256 hash of the token is stored (PCI DSS 8: no readable tokens in the database).

CREATE TABLE mobile_session
(
    token_hash  VARCHAR(64) PRIMARY KEY,                          -- hex SHA-256 of the token
    customer_id BIGINT      NOT NULL REFERENCES bank_customer (id),
    expires_at  TIMESTAMPTZ NOT NULL
);
CREATE INDEX idx_mobile_session_customer ON mobile_session (customer_id);
