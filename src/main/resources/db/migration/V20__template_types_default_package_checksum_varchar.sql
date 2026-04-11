-- Flyway: V20__template_types_default_package_checksum_varchar.sql
-- Normalize checksum column type to VARCHAR(64) to match Hibernate default mapping.

SET NAMES utf8mb4;
SET time_zone = '+00:00';

-- Safety normalization for historical CHAR padding before type conversion.
UPDATE template_types
SET default_package_checksum = TRIM(default_package_checksum)
WHERE default_package_checksum IS NOT NULL;

ALTER TABLE template_types
  MODIFY COLUMN default_package_checksum VARCHAR(64) NULL
  COMMENT 'SHA-256 checksum for default baseline package';

