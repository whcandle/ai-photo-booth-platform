-- Flyway: V7__templates_soft_delete.sql
-- Add soft delete support for templates table

-- 1) Add deleted_at column
ALTER TABLE templates
  ADD COLUMN deleted_at TIMESTAMP NULL AFTER updated_at;

-- 2) Add index for deleted_at (for efficient filtering)
ALTER TABLE templates
  ADD KEY idx_templates_deleted_at (deleted_at);

-- 3) Add composite index for code + deleted_at (to ensure unique code among non-deleted templates)
-- Note: This helps with queries that check for unique code among active templates
ALTER TABLE templates
  ADD KEY idx_templates_code_deleted_at (code, deleted_at);
