-- Locked fields: settings the plug-in code reads (e.g. card-plugin sends bankMerchantId to the bank as the
-- MERCHANT_ID). They cannot be removed in the Dashboard, so a plug-in never loses a setting it depends on.
-- Fields the super admin adds later are not locked.

ALTER TABLE payment_method_field
    ADD COLUMN locked BOOLEAN NOT NULL DEFAULT FALSE;

UPDATE payment_method_field f
SET locked = TRUE
FROM payment_method pm
WHERE pm.id = f.payment_method_id
  AND (pm.code, f.field_key) IN (('CARD', 'bankMerchantId'),
                                 ('QR', 'bankMerchantId'),
                                 ('PAYPAL', 'payeeEmail'),
                                 ('CRYPTO', 'wallet'));
