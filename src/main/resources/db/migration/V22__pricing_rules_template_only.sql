-- Flyway: V22__pricing_rules_template_only.sql
-- Switch pricing rules to template-based pricing only (no item-type fallback).

ALTER TABLE pricing_rules
  ADD COLUMN template_id BIGINT UNSIGNED NULL AFTER merchant_id;

-- Existing item-type seeds/history are intentionally discarded for template-only pricing.
DELETE FROM pricing_rules;

ALTER TABLE pricing_rules
  MODIFY COLUMN template_id BIGINT UNSIGNED NOT NULL;

ALTER TABLE pricing_rules
  ADD CONSTRAINT fk_pricing_template
  FOREIGN KEY (template_id) REFERENCES templates(id)
  ON DELETE RESTRICT ON UPDATE CASCADE;

ALTER TABLE pricing_rules
  DROP COLUMN item_type;

CREATE INDEX idx_pricing_scope_template_effective
  ON pricing_rules(scope, template_id, effective_from, effective_to);
