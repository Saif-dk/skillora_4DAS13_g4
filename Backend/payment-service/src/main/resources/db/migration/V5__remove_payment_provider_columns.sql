-- Remove fields used only by the former payment provider integration.

ALTER TABLE payments
DROP COLUMN IF EXISTS checkout_url,
    DROP COLUMN IF EXISTS transaction_reference;