-- Allow admin-side device unbind (merchant_id can be NULL)
ALTER TABLE devices
    MODIFY COLUMN merchant_id BIGINT UNSIGNED NULL;
