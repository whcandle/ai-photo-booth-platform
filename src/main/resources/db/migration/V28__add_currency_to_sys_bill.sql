-- Flyway: V28__add_currency_to_sys_bill.sql
-- Add currency column to sys_bill and backfill legacy rows.

SET @has_currency_col := (
  SELECT COUNT(1)
  FROM information_schema.columns
  WHERE table_schema = DATABASE()
    AND table_name = 'sys_bill'
    AND column_name = 'currency'
);
SET @sql := IF(@has_currency_col > 0,
  'SELECT 1',
  'ALTER TABLE sys_bill ADD COLUMN currency VARCHAR(8) NOT NULL DEFAULT ''CNY'' AFTER amount'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

UPDATE sys_bill
SET currency = 'CNY'
WHERE currency IS NULL OR TRIM(currency) = '';
