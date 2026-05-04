-- Flyway: V25__add_withdraw_requests_table.sql
-- Add minimal withdraw request table for admin review flow.

CREATE TABLE IF NOT EXISTS withdraw_requests (
  id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  request_no          VARCHAR(64) NOT NULL,
  merchant_id         BIGINT UNSIGNED NOT NULL,
  amount              DECIMAL(12,2) NOT NULL,
  status_code         VARCHAR(16) NOT NULL COMMENT 'Legacy status code, e.g. 0/1/2',
  proof_url           VARCHAR(512) NULL,
  remark              VARCHAR(255) NULL,
  handled_at          TIMESTAMP NULL,
  handled_by_user_id  BIGINT UNSIGNED NULL,
  created_at          TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at          TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  CONSTRAINT uk_withdraw_request_no UNIQUE (request_no),
  CONSTRAINT fk_withdraw_merchant FOREIGN KEY (merchant_id) REFERENCES merchants(id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_withdraw_handled_by FOREIGN KEY (handled_by_user_id) REFERENCES users(id)
    ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE INDEX idx_withdraw_merchant_status_created
  ON withdraw_requests(merchant_id, status_code, created_at);

