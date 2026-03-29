-- Flyway: V12__system_management_tables.sql
-- System management tables: roles, menus, role-menu mapping

CREATE TABLE IF NOT EXISTS sys_roles (
  id               BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  role_name        VARCHAR(64) NOT NULL,
  role_key         VARCHAR(64) NOT NULL,
  role_sort        INT NOT NULL DEFAULT 0,
  status           VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
  remark           VARCHAR(255) NULL,
  created_at       TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at       TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_sys_roles_role_key (role_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS sys_menus (
  id               BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  menu_name        VARCHAR(64) NOT NULL,
  parent_id        BIGINT UNSIGNED NOT NULL DEFAULT 0,
  order_num        INT NOT NULL DEFAULT 0,
  path             VARCHAR(128) NULL,
  component        VARCHAR(255) NULL,
  menu_type        VARCHAR(8) NOT NULL DEFAULT 'M',
  visible          VARCHAR(16) NOT NULL DEFAULT 'SHOW',
  status           VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
  perms            VARCHAR(128) NULL,
  icon             VARCHAR(64) NULL,
  remark           VARCHAR(255) NULL,
  created_at       TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at       TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS sys_role_menu (
  role_id          BIGINT UNSIGNED NOT NULL,
  menu_id          BIGINT UNSIGNED NOT NULL,
  PRIMARY KEY (role_id, menu_id),
  CONSTRAINT fk_sys_role_menu_role FOREIGN KEY (role_id) REFERENCES sys_roles(id)
    ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT fk_sys_role_menu_menu FOREIGN KEY (menu_id) REFERENCES sys_menus(id)
    ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

INSERT INTO sys_roles (role_name, role_key, role_sort, status, remark)
SELECT '管理员', 'ADMIN', 1, 'ACTIVE', 'Platform admin role'
WHERE NOT EXISTS (SELECT 1 FROM sys_roles WHERE role_key = 'ADMIN');

INSERT INTO sys_roles (role_name, role_key, role_sort, status, remark)
SELECT '商家管理员', 'MERCHANT_OWNER', 2, 'ACTIVE', 'Merchant owner role'
WHERE NOT EXISTS (SELECT 1 FROM sys_roles WHERE role_key = 'MERCHANT_OWNER');

INSERT INTO sys_roles (role_name, role_key, role_sort, status, remark)
SELECT '商家员工', 'MERCHANT_STAFF', 3, 'ACTIVE', 'Merchant staff role'
WHERE NOT EXISTS (SELECT 1 FROM sys_roles WHERE role_key = 'MERCHANT_STAFF');

INSERT INTO sys_menus (menu_name, parent_id, order_num, path, component, menu_type, visible, status, perms, icon, remark)
SELECT '系统管理', 0, 90, '/admin/system', NULL, 'M', 'SHOW', 'ACTIVE', NULL, 'setting', 'System management root'
WHERE NOT EXISTS (SELECT 1 FROM sys_menus WHERE menu_name = '系统管理' AND parent_id = 0);

INSERT INTO sys_menus (menu_name, parent_id, order_num, path, component, menu_type, visible, status, perms, icon, remark)
SELECT '用户管理', 1, 1, '/admin/system/users', 'pages/admin/system/UserManagement.vue', 'C', 'SHOW', 'ACTIVE', 'system:user:list', 'user', 'User management'
WHERE NOT EXISTS (SELECT 1 FROM sys_menus WHERE path = '/admin/system/users');

INSERT INTO sys_menus (menu_name, parent_id, order_num, path, component, menu_type, visible, status, perms, icon, remark)
SELECT '角色管理', 1, 2, '/admin/system/roles', 'pages/admin/system/RoleManagement.vue', 'C', 'SHOW', 'ACTIVE', 'system:role:list', 'postcard', 'Role management'
WHERE NOT EXISTS (SELECT 1 FROM sys_menus WHERE path = '/admin/system/roles');

INSERT INTO sys_menus (menu_name, parent_id, order_num, path, component, menu_type, visible, status, perms, icon, remark)
SELECT '权限管理', 1, 3, '/admin/system/menus', 'pages/admin/system/MenuManagement.vue', 'C', 'SHOW', 'ACTIVE', 'system:menu:list', 'lock', 'Permission/menu management'
WHERE NOT EXISTS (SELECT 1 FROM sys_menus WHERE path = '/admin/system/menus');
