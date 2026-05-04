-- Flyway: V26__migrate_legacy_finance_data.sql
-- One-way backfill from legacy finance tables with enum mapping dictionary.
-- Re-runnable: each insert is protected by NOT EXISTS / UNIQUE keys.

CREATE TABLE IF NOT EXISTS migration_job_logs (
  id            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  job_name      VARCHAR(64) NOT NULL,
  step_name     VARCHAR(64) NOT NULL,
  affected_rows INT NOT NULL DEFAULT 0,
  status        VARCHAR(16) NOT NULL DEFAULT 'SUCCESS',
  message       VARCHAR(255) NULL,
  created_at    TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_migration_job_created (job_name, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS finance_migration_issues (
  id             BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  source_table   VARCHAR(64) NOT NULL,
  source_pk      VARCHAR(64) NOT NULL,
  issue_type     VARCHAR(64) NOT NULL,
  raw_value      VARCHAR(128) NULL,
  issue_message  VARCHAR(255) NULL,
  created_at     TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_finance_migration_issue (source_table, source_pk, issue_type, raw_value)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ------------------------------------------------------------
-- Step 1) sys_order -> orders
-- Enum mapping dictionary (legacy -> new status_code):
--   0 -> '0' (PENDING)
--   1 -> '1' (PAID)
--   4 -> '4' (CLOSED)
--   others -> fallback '0' and write issue log
-- ------------------------------------------------------------
SET @has_sys_order := (
  SELECT COUNT(1)
  FROM information_schema.tables
  WHERE table_schema = DATABASE() AND table_name = 'sys_order'
);

SET @sql := IF(
  @has_sys_order > 0,
  "INSERT INTO orders (
      merchant_id, order_no, amount, currency, status_code, paid_at, legacy_source, legacy_ref_id, remark, created_at, updated_at
   )
   SELECT
      o.merchant_id,
      o.order_no,
      o.total_amount,
      'CNY',
      CASE
        WHEN o.status = 0 THEN '0'
        WHEN o.status = 1 THEN '1'
        WHEN o.status = 4 THEN '4'
        ELSE '0'
      END AS status_code,
      o.pay_time,
      'sys_order',
      o.order_id,
      NULL,
      COALESCE(o.create_time, CURRENT_TIMESTAMP),
      COALESCE(o.update_time, COALESCE(o.create_time, CURRENT_TIMESTAMP))
   FROM sys_order o
   JOIN merchants m ON m.id = o.merchant_id
   WHERE o.order_no IS NOT NULL
     AND NOT EXISTS (
       SELECT 1 FROM orders n WHERE n.order_no = o.order_no
     )",
  "SELECT 0"
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @rows_orders := ROW_COUNT();
INSERT INTO migration_job_logs(job_name, step_name, affected_rows, status, message)
VALUES (
  'legacy_finance_migration',
  'orders',
  @rows_orders,
  'SUCCESS',
  IF(@has_sys_order > 0, 'Backfill from sys_order executed', 'Skipped: sys_order not found')
);

SET @sql := IF(
  @has_sys_order > 0,
  "INSERT IGNORE INTO finance_migration_issues(source_table, source_pk, issue_type, raw_value, issue_message)
   SELECT
     'sys_order',
     CAST(o.order_id AS CHAR),
     'UNKNOWN_ORDER_STATUS',
     CAST(o.status AS CHAR),
     'Unknown legacy order status; fallback mapped to 0(PENDING)'
   FROM sys_order o
   WHERE o.status NOT IN (0,1,4)",
  "SELECT 0"
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- ------------------------------------------------------------
-- Step 2) sys_withdrawal_request -> withdraw_requests
-- Enum mapping dictionary (legacy -> new status_code):
--   0 -> '0' (PENDING)
--   1 -> '1' (APPROVED)
--   2 -> '2' (REJECTED)
--   others -> fallback '0' and write issue log
-- ------------------------------------------------------------
SET @has_sys_withdraw := (
  SELECT COUNT(1)
  FROM information_schema.tables
  WHERE table_schema = DATABASE() AND table_name = 'sys_withdrawal_request'
);

SET @sql := IF(
  @has_sys_withdraw > 0,
  "INSERT INTO withdraw_requests (
      request_no, merchant_id, amount, status_code, proof_url, remark, handled_at, handled_by_user_id, created_at, updated_at
   )
   SELECT
      w.request_no,
      w.merchant_id,
      w.amount,
      CASE
        WHEN w.status = 0 THEN '0'
        WHEN w.status = 1 THEN '1'
        WHEN w.status = 2 THEN '2'
        ELSE '0'
      END AS status_code,
      w.proof_image_url,
      w.remark,
      w.handle_time,
      NULL,
      COALESCE(w.create_time, CURRENT_TIMESTAMP),
      COALESCE(w.handle_time, COALESCE(w.create_time, CURRENT_TIMESTAMP))
   FROM sys_withdrawal_request w
   JOIN merchants m ON m.id = w.merchant_id
   WHERE w.request_no IS NOT NULL
     AND NOT EXISTS (
       SELECT 1 FROM withdraw_requests n WHERE n.request_no = w.request_no
     )",
  "SELECT 0"
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @rows_withdraw := ROW_COUNT();
INSERT INTO migration_job_logs(job_name, step_name, affected_rows, status, message)
VALUES (
  'legacy_finance_migration',
  'withdraw_requests',
  @rows_withdraw,
  'SUCCESS',
  IF(@has_sys_withdraw > 0, 'Backfill from sys_withdrawal_request executed', 'Skipped: sys_withdrawal_request not found')
);

SET @sql := IF(
  @has_sys_withdraw > 0,
  "INSERT IGNORE INTO finance_migration_issues(source_table, source_pk, issue_type, raw_value, issue_message)
   SELECT
     'sys_withdrawal_request',
     CAST(w.request_id AS CHAR),
     'UNKNOWN_WITHDRAW_STATUS',
     CAST(w.status AS CHAR),
     'Unknown legacy withdraw status; fallback mapped to 0(PENDING)'
   FROM sys_withdrawal_request w
   WHERE w.status NOT IN (0,1,2)",
  "SELECT 0"
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- ------------------------------------------------------------
-- Step 3) sys_merchant_point_log -> points_ledger
-- Enum mapping dictionary (legacy change_type/action -> new type):
--   recharge -> CREDIT_PURCHASE
--   refund   -> CREDIT_GRANT
--   consume + action like %video% -> CONSUME_VIDEO
--   consume + others              -> CONSUME_IMAGE
--   others                        -> ADJUST (and write issue log)
-- ------------------------------------------------------------
SET @has_point_log := (
  SELECT COUNT(1)
  FROM information_schema.tables
  WHERE table_schema = DATABASE() AND table_name = 'sys_merchant_point_log'
);

SET @sql := IF(
  @has_point_log > 0,
  "INSERT INTO points_ledger (
      merchant_id, type, delta, ref_type, ref_id, note, created_by_user_id, created_at
   )
   SELECT
      l.merchant_id,
      CASE
        WHEN LOWER(l.change_type) = 'recharge' THEN 'CREDIT_PURCHASE'
        WHEN LOWER(l.change_type) = 'refund' THEN 'CREDIT_GRANT'
        WHEN LOWER(l.change_type) = 'consume' AND LOWER(COALESCE(l.action, '')) LIKE '%video%' THEN 'CONSUME_VIDEO'
        WHEN LOWER(l.change_type) = 'consume' THEN 'CONSUME_IMAGE'
        ELSE 'ADJUST'
      END AS mapped_type,
      l.change_amount,
      'LEGACY_POINT_LOG',
      l.related_id,
      l.remark,
      NULL,
      COALESCE(l.create_time, CURRENT_TIMESTAMP)
   FROM sys_merchant_point_log l
   JOIN merchants m ON m.id = l.merchant_id
   WHERE NOT EXISTS (
     SELECT 1
     FROM points_ledger p
     WHERE p.merchant_id = l.merchant_id
       AND p.ref_type = 'LEGACY_POINT_LOG'
       AND (p.ref_id <=> l.related_id)
       AND p.delta = l.change_amount
       AND p.created_at = COALESCE(l.create_time, CURRENT_TIMESTAMP)
   )",
  "SELECT 0"
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @rows_points := ROW_COUNT();
INSERT INTO migration_job_logs(job_name, step_name, affected_rows, status, message)
VALUES (
  'legacy_finance_migration',
  'points_ledger',
  @rows_points,
  'SUCCESS',
  IF(@has_point_log > 0, 'Backfill from sys_merchant_point_log executed', 'Skipped: sys_merchant_point_log not found')
);

SET @sql := IF(
  @has_point_log > 0,
  "INSERT IGNORE INTO finance_migration_issues(source_table, source_pk, issue_type, raw_value, issue_message)
   SELECT
     'sys_merchant_point_log',
     CAST(l.log_id AS CHAR),
     'UNKNOWN_POINT_CHANGE_TYPE',
     l.change_type,
     'Unknown legacy change_type; fallback mapped to ADJUST'
   FROM sys_merchant_point_log l
   WHERE LOWER(COALESCE(l.change_type, '')) NOT IN ('recharge','refund','consume')",
  "SELECT 0"
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

