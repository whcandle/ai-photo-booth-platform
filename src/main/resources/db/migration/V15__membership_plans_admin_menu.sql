-- Flyway: V15__membership_plans_admin_menu.sql
-- Seed menu nodes for Membership Plans administration.

-- 1) Page node under "系统管理"
INSERT INTO sys_menus (menu_name, parent_id, order_num, path, component, menu_type, visible, status, perms, icon, remark)
SELECT
  'Membership Plans',
  (SELECT id FROM sys_menus WHERE path = '/admin/system' LIMIT 1),
  4,
  '/admin/system/membership-plans',
  'pages/admin/system/MembershipPlans.vue',
  'C',
  'SHOW',
  'ACTIVE',
  'system:membershipPlan:view',
  'cards',
  'Membership plans management'
WHERE NOT EXISTS (SELECT 1 FROM sys_menus WHERE path = '/admin/system/membership-plans');

-- 2) Button nodes (menu_type = 'F')
INSERT INTO sys_menus (menu_name, parent_id, order_num, path, component, menu_type, visible, status, perms, icon, remark)
SELECT
  'Add Membership Plan',
  (SELECT id FROM sys_menus WHERE path = '/admin/system/membership-plans' LIMIT 1),
  1,
  NULL,
  NULL,
  'F',
  'SHOW',
  'ACTIVE',
  'system:membershipPlan:add',
  'plus',
  'Add membership plan'
WHERE NOT EXISTS (SELECT 1 FROM sys_menus WHERE perms = 'system:membershipPlan:add');

INSERT INTO sys_menus (menu_name, parent_id, order_num, path, component, menu_type, visible, status, perms, icon, remark)
SELECT
  'Edit Membership Plan',
  (SELECT id FROM sys_menus WHERE path = '/admin/system/membership-plans' LIMIT 1),
  2,
  NULL,
  NULL,
  'F',
  'SHOW',
  'ACTIVE',
  'system:membershipPlan:edit',
  'edit',
  'Edit membership plan'
WHERE NOT EXISTS (SELECT 1 FROM sys_menus WHERE perms = 'system:membershipPlan:edit');

INSERT INTO sys_menus (menu_name, parent_id, order_num, path, component, menu_type, visible, status, perms, icon, remark)
SELECT
  'Change Membership Plan Status',
  (SELECT id FROM sys_menus WHERE path = '/admin/system/membership-plans' LIMIT 1),
  3,
  NULL,
  NULL,
  'F',
  'SHOW',
  'ACTIVE',
  'system:membershipPlan:changeStatus',
  'switch-button',
  'Change membership plan status'
WHERE NOT EXISTS (SELECT 1 FROM sys_menus WHERE perms = 'system:membershipPlan:changeStatus');

INSERT INTO sys_menus (menu_name, parent_id, order_num, path, component, menu_type, visible, status, perms, icon, remark)
SELECT
  'Remove Membership Plan (Soft Disable)',
  (SELECT id FROM sys_menus WHERE path = '/admin/system/membership-plans' LIMIT 1),
  4,
  NULL,
  NULL,
  'F',
  'SHOW',
  'ACTIVE',
  'system:membershipPlan:remove',
  'delete',
  'Soft disable membership plan'
WHERE NOT EXISTS (SELECT 1 FROM sys_menus WHERE perms = 'system:membershipPlan:remove');

-- 3) Map ADMIN role to these button nodes (optional; ADMIN already gets all button perms, but keep consistent)
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id
FROM sys_roles r
         JOIN sys_menus m ON m.menu_type = 'F'
WHERE r.role_key = 'ADMIN'
  AND m.perms IN ('system:membershipPlan:add', 'system:membershipPlan:edit', 'system:membershipPlan:changeStatus', 'system:membershipPlan:remove')
  AND NOT EXISTS (
    SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = r.id AND rm.menu_id = m.id
  );

