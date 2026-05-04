-- Flyway: V32__add_sys_custom_requirement_table.sql
-- Add legacy-compatible demand ticket table used by admin request management.

CREATE TABLE IF NOT EXISTS sys_custom_requirement (
  req_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  merchant_id BIGINT UNSIGNED NOT NULL,
  req_type VARCHAR(64) NOT NULL,
  req_desc TEXT NOT NULL,
  status VARCHAR(32) NOT NULL DEFAULT 'pending',
  del_flag CHAR(1) NOT NULL DEFAULT '0',
  create_by VARCHAR(64) NULL,
  create_time DATETIME NULL DEFAULT CURRENT_TIMESTAMP,
  update_by VARCHAR(64) NULL,
  update_time DATETIME NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  remark VARCHAR(255) NULL,
  PRIMARY KEY (req_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

SET @has_merchant_status_idx := (
  SELECT COUNT(1)
  FROM information_schema.statistics
  WHERE table_schema = DATABASE()
    AND table_name = 'sys_custom_requirement'
    AND index_name = 'idx_req_merchant_status'
);
SET @sql := IF(@has_merchant_status_idx > 0,
  'SELECT 1',
  'CREATE INDEX idx_req_merchant_status ON sys_custom_requirement(merchant_id, status)'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @has_create_time_idx := (
  SELECT COUNT(1)
  FROM information_schema.statistics
  WHERE table_schema = DATABASE()
    AND table_name = 'sys_custom_requirement'
    AND index_name = 'idx_req_create_time'
);
SET @sql := IF(@has_create_time_idx > 0,
  'SELECT 1',
  'CREATE INDEX idx_req_create_time ON sys_custom_requirement(create_time)'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @has_del_flag_idx := (
  SELECT COUNT(1)
  FROM information_schema.statistics
  WHERE table_schema = DATABASE()
    AND table_name = 'sys_custom_requirement'
    AND index_name = 'idx_req_del_flag'
);
SET @sql := IF(@has_del_flag_idx > 0,
  'SELECT 1',
  'CREATE INDEX idx_req_del_flag ON sys_custom_requirement(del_flag)'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
