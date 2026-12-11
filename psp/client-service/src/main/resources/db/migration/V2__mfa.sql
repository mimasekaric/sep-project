-- MFA with an Authenticator app (TOTP, RFC 6238) for PSP Dashboard users - PCI DSS 8.4.
-- mfa_secret_enc (V1) holds the AES-GCM encrypted TOTP secret; it is set during the setup but counts only
-- after the user confirmed it with a valid code (mfa_enabled).

ALTER TABLE psp_user
    ADD COLUMN mfa_enabled   BOOLEAN NOT NULL DEFAULT FALSE,
    -- last accepted TOTP time step (unix time / 30 s): a code can be used only once (replay protection)
    ADD COLUMN mfa_last_step BIGINT;
