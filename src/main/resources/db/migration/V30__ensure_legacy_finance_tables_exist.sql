-- Flyway: V30__ensure_legacy_finance_tables_exist.sql
-- Ensure required legacy finance tables exist for JPA validate mode.

CREATE TABLE IF NOT EXISTS sys_merchant_point_log (
  log_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  merchant_id BIGINT UNSIGNED NOT NULL,
  template_name VARCHAR(255) NULL,
  action VARCHAR(64) NULL,
  change_type VARCHAR(32) NULL,
  change_amount INT NOT NULL,
  related_id BIGINT NULL,
  create_time DATETIME NULL DEFAULT CURRENT_TIMESTAMP,
  remark VARCHAR(255) NULL,
  PRIMARY KEY (log_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS sys_order (
  order_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  order_no VARCHAR(64) NOT NULL,
  merchant_id BIGINT UNSIGNED NOT NULL,
  event_id BIGINT NULL,
  template_id BIGINT NULL,
  total_amount DECIMAL(15, 2) NOT NULL,
  merchant_income DECIMAL(15, 2) NULL DEFAULT 0,
  platform_income DECIMAL(15, 2) NULL DEFAULT 0,
  status TINYINT NOT NULL DEFAULT 0,
  pay_channel VARCHAR(20) NULL DEFAULT 'ALIPAY',
  third_party_no VARCHAR(100) NULL,
  session_id VARCHAR(64) NULL,
  pay_time DATETIME NULL,
  create_time DATETIME NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (order_id),
  UNIQUE KEY uk_order_no (order_no),
  KEY idx_merchant_finance (merchant_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS sys_withdrawal_request (
  request_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  request_no VARCHAR(64) NOT NULL,
  merchant_id BIGINT UNSIGNED NOT NULL,
  amount DECIMAL(15, 2) NOT NULL,
  status TINYINT NOT NULL DEFAULT 0,
  proof_image_url VARCHAR(512) NULL,
  remark VARCHAR(255) NULL,
  create_time DATETIME NULL DEFAULT CURRENT_TIMESTAMP,
  handle_time DATETIME NULL,
  PRIMARY KEY (request_id),
  UNIQUE KEY uk_request_no (request_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
