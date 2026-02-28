-- Flyway: V8__provider_capabilities_input_constraints.sql
-- Add input constraint fields to provider_capabilities

ALTER TABLE provider_capabilities
  ADD COLUMN input_max_bytes BIGINT NULL AFTER default_params_json,
  ADD COLUMN input_max_side INT NULL AFTER input_max_bytes,
  ADD COLUMN input_max_pixels BIGINT NULL AFTER input_max_side,
  ADD COLUMN accept_formats JSON NULL AFTER input_max_pixels,
  ADD COLUMN default_quality INT NULL AFTER accept_formats;

