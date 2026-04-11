-- Flyway: V19__template_types_default_package.sql
-- template_types: add default baseline package for version creation fallback (MVP).

SET NAMES utf8mb4;
SET time_zone = '+00:00';

ALTER TABLE template_types
  ADD COLUMN default_package_object_key VARCHAR(255) NULL COMMENT 'Default baseline package OSS object key (for new version fallback)',
  ADD COLUMN default_package_checksum CHAR(64) NULL COMMENT 'SHA-256 checksum for default baseline package';

