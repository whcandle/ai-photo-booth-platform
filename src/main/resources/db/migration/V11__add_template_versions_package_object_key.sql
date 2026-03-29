-- Flyway: V11__add_template_versions_package_object_key.sql
-- Add package_object_key field to template_versions table

ALTER TABLE template_versions
  ADD COLUMN package_object_key VARCHAR(512) NULL;
