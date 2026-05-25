-- Flyway: V34__add_currency_columns.sql
-- Add currency column to merchants and sys_order tables.

ALTER TABLE merchants ADD COLUMN currency VARCHAR(8) NOT NULL DEFAULT 'USD' AFTER timezone;
ALTER TABLE sys_order ADD COLUMN currency VARCHAR(8) NOT NULL DEFAULT 'USD' AFTER total_amount;
