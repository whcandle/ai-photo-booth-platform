-- Flyway: V13__pricing_rules_admin_menu.sql
-- Seed menu nodes for Pricing Rules administration (GLOBAL-only).

-- 1) Page node under "系统管理"
INSERT INTO sys_menus (menu_name, parent_id, order_num, path, component, menu_type, visible, status, perms, icon, remark)
SELECT
  'Pricing Rules',
  (SELECT id FROM sys_menus WHERE path = '/admin/system' LIMIT 1),
  4,
  '/admin/system/pricing-rules',
  'pages/admin/system/PricingRules.vue',
  'C',
  'SHOW',
  'ACTIVE',
  'system:pricingRule:view',
  'price-check',
  'Pricing rules management'
WHERE NOT EXISTS (SELECT 1 FROM sys_menus WHERE path = '/admin/system/pricing-rules');

-- 2) Button nodes (menu_type = 'F')
INSERT INTO sys_menus (menu_name, parent_id, order_num, path, component, menu_type, visible, status, perms, icon, remark)
SELECT
  'Add Pricing Rule',
  (SELECT id FROM sys_menus WHERE path = '/admin/system/pricing-rules' LIMIT 1),
  1,
  NULL,
  NULL,
  'F',
  'SHOW',
  'ACTIVE',
  'system:pricingRule:add',
  'plus',
  'Add pricing rule'
WHERE NOT EXISTS (SELECT 1 FROM sys_menus WHERE perms = 'system:pricingRule:add');

INSERT INTO sys_menus (menu_name, parent_id, order_num, path, component, menu_type, visible, status, perms, icon, remark)
SELECT
  'Edit Pricing Rule',
  (SELECT id FROM sys_menus WHERE path = '/admin/system/pricing-rules' LIMIT 1),
  2,
  NULL,
  NULL,
  'F',
  'SHOW',
  'ACTIVE',
  'system:pricingRule:edit',
  'edit',
  'Edit pricing rule'
WHERE NOT EXISTS (SELECT 1 FROM sys_menus WHERE perms = 'system:pricingRule:edit');

INSERT INTO sys_menus (menu_name, parent_id, order_num, path, component, menu_type, visible, status, perms, icon, remark)
SELECT
  'Deactivate Pricing Rule',
  (SELECT id FROM sys_menus WHERE path = '/admin/system/pricing-rules' LIMIT 1),
  3,
  NULL,
  NULL,
  'F',
  'SHOW',
  'ACTIVE',
  'system:pricingRule:deactivate',
  'switch-button',
  'Deactivate pricing rule'
WHERE NOT EXISTS (SELECT 1 FROM sys_menus WHERE perms = 'system:pricingRule:deactivate');

-- 3) Map ADMIN role to these button nodes (optional but consistent)
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id
FROM sys_roles r
         JOIN sys_menus m ON m.menu_type = 'F'
WHERE r.role_key = 'ADMIN'
  AND m.perms IN ('system:pricingRule:add', 'system:pricingRule:edit', 'system:pricingRule:deactivate')
  AND NOT EXISTS (
    SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = r.id AND rm.menu_id = m.id
  );

