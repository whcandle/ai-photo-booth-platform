-- Flyway: V14__membership_plans_duration_description.sql
-- Add duration_months and description fields to support legacy 1/3/6/12 month packages.

ALTER TABLE membership_plans
  ADD COLUMN duration_months INT NOT NULL DEFAULT 12,
  ADD COLUMN description VARCHAR(500) NULL;

-- Keep existing seed plans consistent: YEAR => 12 months
UPDATE membership_plans
SET duration_months = 12
WHERE billing_period = 'YEAR';

