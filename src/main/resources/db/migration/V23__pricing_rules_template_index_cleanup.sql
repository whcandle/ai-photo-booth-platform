-- Flyway: V23__pricing_rules_template_index_cleanup.sql
-- Cleanup legacy pricing index and enforce template-based index shape.

SET @has_old_idx := (
  SELECT COUNT(1)
  FROM information_schema.statistics
  WHERE table_schema = DATABASE()
    AND table_name = 'pricing_rules'
    AND index_name = 'idx_pricing_scope'
);
SET @sql := IF(@has_old_idx > 0,
  'DROP INDEX idx_pricing_scope ON pricing_rules',
  'SELECT 1'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @has_new_idx := (
  SELECT COUNT(1)
  FROM information_schema.statistics
  WHERE table_schema = DATABASE()
    AND table_name = 'pricing_rules'
    AND index_name = 'idx_pricing_scope_template_effective'
);
SET @sql := IF(@has_new_idx > 0,
  'DROP INDEX idx_pricing_scope_template_effective ON pricing_rules',
  'SELECT 1'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

CREATE INDEX idx_pricing_scope_template_effective
  ON pricing_rules(scope, template_id, effective_from, effective_to);
