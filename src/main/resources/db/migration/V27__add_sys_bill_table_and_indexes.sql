-- Flyway: V27__add_sys_bill_table_and_indexes.sql
-- Add sys_bill for legacy-compatible finance bill list source.

CREATE TABLE IF NOT EXISTS sys_bill (
  bill_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  bill_code VARCHAR(64) NOT NULL,
  merchant_id BIGINT UNSIGNED NOT NULL,
  bill_type VARCHAR(32) NOT NULL,
  amount DECIMAL(12, 2) NOT NULL,
  payment_method VARCHAR(32) NULL,
  status VARCHAR(32) NULL,
  related_id VARCHAR(64) NULL,
  create_by VARCHAR(64) NULL,
  create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by VARCHAR(64) NULL,
  update_time TIMESTAMP NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  remark VARCHAR(255) NULL,
  PRIMARY KEY (bill_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

SET @has_bill_code_uk := (
  SELECT COUNT(1)
  FROM information_schema.statistics
  WHERE table_schema = DATABASE()
    AND table_name = 'sys_bill'
    AND index_name = 'uk_sys_bill_code'
);
SET @sql := IF(@has_bill_code_uk > 0,
  'SELECT 1',
  'ALTER TABLE sys_bill ADD UNIQUE KEY uk_sys_bill_code (bill_code)'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @has_merchant_idx := (
  SELECT COUNT(1)
  FROM information_schema.statistics
  WHERE table_schema = DATABASE()
    AND table_name = 'sys_bill'
    AND index_name = 'idx_sys_bill_merchant_time'
);
SET @sql := IF(@has_merchant_idx > 0,
  'SELECT 1',
  'CREATE INDEX idx_sys_bill_merchant_time ON sys_bill(merchant_id, create_time)'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @has_status_idx := (
  SELECT COUNT(1)
  FROM information_schema.statistics
  WHERE table_schema = DATABASE()
    AND table_name = 'sys_bill'
    AND index_name = 'idx_sys_bill_status'
);
SET @sql := IF(@has_status_idx > 0,
  'SELECT 1',
  'CREATE INDEX idx_sys_bill_status ON sys_bill(status)'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
