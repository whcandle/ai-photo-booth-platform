-- Flyway: V10__template_drafts_tables.sql
-- Create template_drafts, template_draft_assets, and template_builds tables

-- 1) template_drafts
CREATE TABLE template_drafts (
  id               BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  template_id      BIGINT UNSIGNED NOT NULL,
  base_version_id  BIGINT UNSIGNED NULL,
  editor_type      VARCHAR(32) NOT NULL,
  schema_version   VARCHAR(32) NOT NULL,
  editor_state_json LONGTEXT NOT NULL,
  status           VARCHAR(32) NOT NULL DEFAULT 'DRAFT',
  created_at       TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at       TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  CONSTRAINT fk_template_drafts_template FOREIGN KEY (template_id) REFERENCES templates(id)
    ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT fk_template_drafts_base_version FOREIGN KEY (base_version_id) REFERENCES template_versions(id)
    ON DELETE SET NULL ON UPDATE CASCADE,
  KEY idx_template_drafts_template_id (template_id),
  KEY idx_template_drafts_updated_at (updated_at),
  KEY idx_template_drafts_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 2) template_draft_assets
CREATE TABLE template_draft_assets (
  id               BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  draft_id         BIGINT UNSIGNED NOT NULL,
  storage_url      VARCHAR(512) NOT NULL,
  sha256           VARCHAR(64) NOT NULL,
  meta_json        JSON NULL,
  created_at       TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at       TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  CONSTRAINT fk_template_draft_assets_draft FOREIGN KEY (draft_id) REFERENCES template_drafts(id)
    ON DELETE CASCADE ON UPDATE CASCADE,
  KEY idx_template_draft_assets_draft_id (draft_id),
  KEY idx_template_draft_assets_updated_at (updated_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 3) template_builds
CREATE TABLE template_builds (
  id               BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  draft_id         BIGINT UNSIGNED NOT NULL,
  version_semver   VARCHAR(32) NOT NULL,
  output_zip_url   VARCHAR(512) NOT NULL,
  checksum_sha256  VARCHAR(64) NOT NULL,
  build_log_json   LONGTEXT NULL,
  status           VARCHAR(32) NOT NULL DEFAULT 'PENDING',
  created_at       TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at       TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  CONSTRAINT fk_template_builds_draft FOREIGN KEY (draft_id) REFERENCES template_drafts(id)
    ON DELETE CASCADE ON UPDATE CASCADE,
  KEY idx_template_builds_draft_id (draft_id),
  KEY idx_template_builds_updated_at (updated_at),
  KEY idx_template_builds_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
