-- Flyway: V31__add_sys_tiered_price_table.sql
-- Add legacy-compatible sys_tiered_price table for sales-side tiered pricing.

CREATE TABLE IF NOT EXISTS sys_tiered_price (
  price_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  name VARCHAR(100) NOT NULL,
  min_points INT NOT NULL DEFAULT 0,
  max_points INT NOT NULL DEFAULT -1,
  price_per_point DECIMAL(10, 4) NOT NULL,
  status VARCHAR(20) NOT NULL DEFAULT 'active',
  create_by VARCHAR(64) NULL,
  create_time DATETIME NULL DEFAULT CURRENT_TIMESTAMP,
  update_by VARCHAR(64) NULL,
  update_time DATETIME NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  remark VARCHAR(255) NULL,
  PRIMARY KEY (price_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

SET @has_status_idx := (
  SELECT COUNT(1)
  FROM information_schema.statistics
  WHERE table_schema = DATABASE()
    AND table_name = 'sys_tiered_price'
    AND index_name = 'idx_tiered_status'
);
SET @sql := IF(@has_status_idx > 0,
  'SELECT 1',
  'CREATE INDEX idx_tiered_status ON sys_tiered_price(status)'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @has_min_points_idx := (
  SELECT COUNT(1)
  FROM information_schema.statistics
  WHERE table_schema = DATABASE()
    AND table_name = 'sys_tiered_price'
    AND index_name = 'idx_tiered_min_points'
);
SET @sql := IF(@has_min_points_idx > 0,
  'SELECT 1',
  'CREATE INDEX idx_tiered_min_points ON sys_tiered_price(min_points)'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
