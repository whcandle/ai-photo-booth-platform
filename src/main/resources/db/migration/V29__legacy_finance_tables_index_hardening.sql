-- Flyway: V29__legacy_finance_tables_index_hardening.sql
-- Add required indexes for legacy finance tables.

SET @has_point_table := (
  SELECT COUNT(1)
  FROM information_schema.tables
  WHERE table_schema = DATABASE()
    AND table_name = 'sys_merchant_point_log'
);
SET @has_point_idx := (
  SELECT COUNT(1)
  FROM information_schema.statistics
  WHERE table_schema = DATABASE()
    AND table_name = 'sys_merchant_point_log'
    AND index_name = 'idx_point_log_merchant_time'
);
SET @has_point_equivalent_idx := (
  SELECT COUNT(1)
  FROM (
    SELECT index_name, GROUP_CONCAT(column_name ORDER BY seq_in_index) AS cols
    FROM information_schema.statistics
    WHERE table_schema = DATABASE()
      AND table_name = 'sys_merchant_point_log'
    GROUP BY index_name
  ) t
  WHERE t.cols = 'merchant_id,create_time'
);
SET @sql := IF(@has_point_table = 0 OR @has_point_idx > 0 OR @has_point_equivalent_idx > 0,
  'SELECT 1',
  'CREATE INDEX idx_point_log_merchant_time ON sys_merchant_point_log(merchant_id, create_time)'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @has_order_table := (
  SELECT COUNT(1)
  FROM information_schema.tables
  WHERE table_schema = DATABASE()
    AND table_name = 'sys_order'
);
SET @has_order_idx := (
  SELECT COUNT(1)
  FROM information_schema.statistics
  WHERE table_schema = DATABASE()
    AND table_name = 'sys_order'
    AND index_name = 'idx_sys_order_merchant_status_no_time'
);
SET @has_order_equivalent_idx := (
  SELECT COUNT(1)
  FROM (
    SELECT index_name, GROUP_CONCAT(column_name ORDER BY seq_in_index) AS cols
    FROM information_schema.statistics
    WHERE table_schema = DATABASE()
      AND table_name = 'sys_order'
    GROUP BY index_name
  ) t
  WHERE t.cols = 'merchant_id,status,order_no,create_time'
);
SET @sql := IF(@has_order_table = 0 OR @has_order_idx > 0 OR @has_order_equivalent_idx > 0,
  'SELECT 1',
  'CREATE INDEX idx_sys_order_merchant_status_no_time ON sys_order(merchant_id, status, order_no, create_time)'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @has_withdraw_table := (
  SELECT COUNT(1)
  FROM information_schema.tables
  WHERE table_schema = DATABASE()
    AND table_name = 'sys_withdrawal_request'
);
SET @has_withdraw_idx := (
  SELECT COUNT(1)
  FROM information_schema.statistics
  WHERE table_schema = DATABASE()
    AND table_name = 'sys_withdrawal_request'
    AND index_name = 'idx_withdraw_status_merchant_time'
);
SET @has_withdraw_equivalent_idx := (
  SELECT COUNT(1)
  FROM (
    SELECT index_name, GROUP_CONCAT(column_name ORDER BY seq_in_index) AS cols
    FROM information_schema.statistics
    WHERE table_schema = DATABASE()
      AND table_name = 'sys_withdrawal_request'
    GROUP BY index_name
  ) t
  WHERE t.cols = 'status,merchant_id,create_time'
);
SET @sql := IF(@has_withdraw_table = 0 OR @has_withdraw_idx > 0 OR @has_withdraw_equivalent_idx > 0,
  'SELECT 1',
  'CREATE INDEX idx_withdraw_status_merchant_time ON sys_withdrawal_request(status, merchant_id, create_time)'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
