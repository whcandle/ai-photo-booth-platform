-- Flyway: V9__templates_designer_type.sql
-- Add designer_type field to templates table

ALTER TABLE templates
  ADD COLUMN designer_type VARCHAR(32) NOT NULL DEFAULT 'GENERIC_V1' AFTER type;
