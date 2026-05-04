-- Flyway: V24__add_orders_table.sql
-- Add minimal orders table for admin finance order module.

CREATE TABLE IF NOT EXISTS orders (
  id             BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  merchant_id    BIGINT UNSIGNED NOT NULL,
  order_no       VARCHAR(64) NOT NULL,
  amount         DECIMAL(12,2) NOT NULL,
  currency       VARCHAR(8) NOT NULL DEFAULT 'CNY',
  status_code    VARCHAR(16) NOT NULL COMMENT 'Legacy status code, e.g. 0/1/4',
  paid_at        TIMESTAMP NULL,
  legacy_source  VARCHAR(32) NULL,
  legacy_ref_id  BIGINT UNSIGNED NULL,
  remark         VARCHAR(255) NULL,
  created_at     TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at     TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  CONSTRAINT fk_orders_merchant FOREIGN KEY (merchant_id) REFERENCES merchants(id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT uk_orders_order_no UNIQUE (order_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE INDEX idx_orders_merchant_status_created
  ON orders(merchant_id, status_code, created_at);

CREATE INDEX idx_orders_paid_at
  ON orders(paid_at);

