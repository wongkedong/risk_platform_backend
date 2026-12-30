-- Phase 4C Task 1: workspace (PERMITFLAG A/B/C) menus and 3-role sandbox seed.
-- Idempotent: every statement uses INSERT IGNORE / fixed keys / idempotent UPDATE.
-- Demo accounts (sandbox only, plain-text password Admin@12345):
--   analyst  / Admin@12345  ADMINFLAG='N'  business workspace only (B+C menus)
--   sysadmin / Admin@12345  ADMINFLAG='Y'  admin workspace only (A+C menus)
--   admin    / Admin@12345  ADMINFLAG='S'  dual workspace (A+B+C menus)
SET NAMES utf8mb4;
USE cebrisk;

-- ============================================================
-- 1. Accounts: analyst (N), sysadmin (Y), admin (S)
-- ============================================================
INSERT IGNORE INTO `sys_users`
(`USERID`, `ORGID`, `USERNAME`, `PASSWORD`, `STATUS`, `ADMINFLAG`, `ERRORTIMES`, `EFFECTFLAG`,
 `CREATEDATE`, `LSTMNTDATE`, `LSTMNTUSER`)
VALUES
('analyst', 'ORG_DEMO', '业务分析员', '$2a$10$2oqclenJHBtptA/mcEgaruP0wvGOwiwVq6d/O5nnmafehPrj6cYLK', 1, 'N', 0, 'E', '2026-12-30 09:00:00', '2026-12-30 09:00:00', 'padmin'),
('sysadmin', 'ROOT', '系统管理员', '$2a$10$2oqclenJHBtptA/mcEgaruP0wvGOwiwVq6d/O5nnmafehPrj6cYLK', 1, 'Y', 0, 'E', '2026-12-30 09:00:00', '2026-12-30 09:00:00', 'padmin'),
('admin', 'ROOT', '双空间管理员', '$2a$10$2oqclenJHBtptA/mcEgaruP0wvGOwiwVq6d/O5nnmafehPrj6cYLK', 1, 'S', 0, 'E', '2026-12-30 09:00:00', '2026-12-30 09:00:00', 'padmin');

INSERT IGNORE INTO `tm_sys_role`
(`ROLEID`, `ROLENAME`, `ORGID`, `ROLETYPE`, `TMFLAG`, `SHAREFLAG`, `DESCRIPTION`, `LSTMNTDATE`, `LSTMNTUSER`, `EFFECTFLAG`)
VALUES
('ROLE_ANALYST', '业务分析员角色', 'ORG_DEMO', 'A', 'E', 'N', 'Phase4C 业务工作台角色（B+C 菜单）', '2026-12-30 09:00:00', 'padmin', 'E'),
('ROLE_SYSADMIN', '系统管理员角色', 'ROOT', 'A', 'E', 'N', 'Phase4C 管理控制台角色（A+C 菜单）', '2026-12-30 09:00:00', 'padmin', 'E'),
('ROLE_DUAL', '双空间管理员角色', 'ROOT', 'A', 'E', 'N', 'Phase4C 双空间验收角色（A+B+C 菜单）', '2026-12-30 09:00:00', 'padmin', 'E');

INSERT IGNORE INTO `tm_sys_userrole`
(`USERID`, `ROLEID`, `LSTMNTDATE`, `LSTMNTUSER`, `EFFECTFLAG`)
VALUES
('analyst', 'ROLE_ANALYST', '2026-12-30 09:00:00', 'padmin', 'E'),
('sysadmin', 'ROLE_SYSADMIN', '2026-12-30 09:00:00', 'padmin', 'E'),
('admin', 'ROLE_DUAL', '2026-12-30 09:00:00', 'padmin', 'E');

-- ============================================================
-- 2. Domain classification of existing datamid management modules -> A
-- ============================================================
UPDATE `tm_module`
SET `PERMITFLAG` = 'A', `LSTMNTUSER` = 'padmin', `LSTMNTDATE` = '2026-12-30 09:00:00'
WHERE `MODULEID` IN ('DM_DATASOURCE', 'DM_MODEL', 'DM_ETL', 'DM_TASK', 'DM_CACHE');

-- ============================================================
-- 3. New A (admin/ops) and C (common) menus + dashboard B menu
-- ============================================================
INSERT IGNORE INTO `tm_module`
(`MODULEID`, `MODULENAME`, `FUMODULEID`, `GROUPID`, `SYSID`, `MODULETYPE`, `ORDE`, `ICON`,
 `PERMITTAG`, `PERMITFLAG`, `SHOWFLAG`, `URLPATH`, `ROUTERURL`, `COMPONENTURL`,
 `TM_FLAG`, `EFFECTFLAG`, `LSTMNTUSER`, `LSTMNTDATE`)
VALUES
('BIZ_DASHBOARD', '驾驶舱', NULL, 'dashboard', 'GD-ZHFX', 'module', 0, 'dashboard', 'dashboard:view', 'B', 'Y', '/dashboard', '/dashboard', 'dashboard-index', 'E', 'E', 'padmin', '2026-12-30 09:00:00'),
('P4C_ADMIN_USER', '用户管理', NULL, 'admin', 'TICM-ZT', 'module', 6, 'user', 'rbac:user:view', 'A', 'Y', '/admin/users', '/admin/users', 'admin-users', 'E', 'E', 'padmin', '2026-12-30 09:00:00'),
('P4C_ADMIN_ROLE', '角色管理', NULL, 'admin', 'TICM-ZT', 'module', 7, 'user-filled', 'rbac:role:view', 'A', 'Y', '/admin/roles', '/admin/roles', 'admin-roles', 'E', 'E', 'padmin', '2026-12-30 09:00:00'),
('P4C_ADMIN_ORG', '机构管理', NULL, 'admin', 'TICM-ZT', 'module', 8, 'office-building', 'rbac:org:view', 'A', 'Y', '/admin/orgs', '/admin/orgs', 'admin-orgs', 'E', 'E', 'padmin', '2026-12-30 09:00:00'),
('P4C_ADMIN_MENU', '菜单与权限', NULL, 'admin', 'TICM-ZT', 'module', 9, 'menu', 'rbac:menu:view', 'A', 'Y', '/admin/menus', '/admin/menus', 'admin-menus', 'E', 'E', 'padmin', '2026-12-30 09:00:00'),
('P4C_DICT', '统一字典', NULL, 'admin', 'TICM-ZT', 'module', 10, 'collection', 'platform:dict:view', 'A', 'Y', '/admin/dicts', '/admin/dicts', 'admin-dicts', 'E', 'E', 'padmin', '2026-12-30 09:00:00'),
('P4C_BIZDATE', '平台日管理', NULL, 'admin', 'TICM-ZT', 'module', 11, 'calendar', 'platform:bizdate:update', 'A', 'Y', '/admin/biz-date', '/admin/biz-date', 'admin-biz-date', 'E', 'E', 'padmin', '2026-12-30 09:00:00'),
('P4C_SEMANTIC', '声明式语义视图', NULL, 'admin', 'TICM-ZT', 'module', 12, 'view', 'datamid:semantic:view', 'A', 'Y', '/admin/semantic-views', '/admin/semantic-views', 'admin-semantic-views', 'E', 'E', 'padmin', '2026-12-30 09:00:00'),
('P4C_DQ', '数据质量探针', NULL, 'admin', 'TICM-ZT', 'module', 13, 'check', 'platform:dq:view', 'A', 'Y', '/admin/data-quality', '/admin/data-quality', 'admin-data-quality', 'E', 'E', 'padmin', '2026-12-30 09:00:00'),
('P4C_CONFIGPACK', '标品配置包', NULL, 'admin', 'TICM-ZT', 'module', 14, 'box', 'platform:configpack:view', 'A', 'Y', '/admin/config-packs', '/admin/config-packs', 'admin-config-packs', 'E', 'E', 'padmin', '2026-12-30 09:00:00'),
('P4C_PERSONAL', '个人设置', NULL, 'personal', 'TICM-ZT', 'module', 1, 'setting', 'personal:settings:view', 'C', 'Y', '/personal/settings', '/personal/settings', 'personal-settings', 'E', 'E', 'padmin', '2026-12-30 09:00:00'),
('P4C_DOWNLOAD', '下载中心', NULL, 'download', 'TICM-ZT', 'module', 2, 'download', 'platform:download:view', 'C', 'Y', '/downloads', '/downloads', 'download-center', 'E', 'E', 'padmin', '2026-12-30 09:00:00');

-- ============================================================
-- 4. Admin button permissions used by management controllers
-- ============================================================
INSERT IGNORE INTO `tm_module_btn`
(`MODULEID`, `BTNKEY`, `BTNNM`, `PERMITTAG`, `PERMITFLAG`, `SHOWFLAG`, `TM_FLAG`, `EFFECTFLAG`)
VALUES
('DM_DATASOURCE', 'admin', '中台管理查看', 'datamid:admin:view', 'A', 'Y', 'E', 'E'),
('P4C_SEMANTIC', 'write', '语义视图维护', 'datamid:semantic:write', 'A', 'Y', 'E', 'E'),
('P4C_BIZDATE', 'advance', '平台日推进', 'platform:bizdate:advance', 'A', 'Y', 'E', 'E');

INSERT IGNORE INTO `tm_role_btn_permit`
(`ROLEID`, `MODULEID`, `BTNKEY`, `TM_CREATETIME`, `TM_CREATER`, `TM_ORGID`, `TM_UPDATETIME`, `TM_UPDATER`)
VALUES
('ROLE_SYSADMIN', 'DM_DATASOURCE', 'admin', '2026-12-30 09:00:00', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin'),
('ROLE_SYSADMIN', 'P4C_SEMANTIC', 'write', '2026-12-30 09:00:00', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin'),
('ROLE_SYSADMIN', 'P4C_BIZDATE', 'advance', '2026-12-30 09:00:00', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin'),
('ROLE_DUAL', 'DM_DATASOURCE', 'admin', '2026-12-30 09:00:00', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin'),
('ROLE_DUAL', 'P4C_SEMANTIC', 'write', '2026-12-30 09:00:00', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin'),
('ROLE_DUAL', 'P4C_BIZDATE', 'advance', '2026-12-30 09:00:00', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin');

-- ============================================================
-- 5. Role-module grants by PERMITFLAG domain (idempotent via PK)
-- ============================================================
INSERT IGNORE INTO `tm_role_module_permit`
(`ROLEID`, `MODULEID`, `TM_CREATETIME`, `TM_CREATER`, `TM_ORGID`, `TM_UPDATETIME`, `TM_UPDATER`)
SELECT 'ROLE_ANALYST', m.`MODULEID`, '2026-12-30 09:00:00', 'padmin', 'ORG_DEMO',
       '2026-12-30 09:00:00', 'padmin'
FROM `tm_module` m
WHERE m.`SYSID` IN ('GD-ZHFX', 'TICM-ZT')
  AND m.`TM_FLAG` = 'E' AND m.`EFFECTFLAG` = 'E'
  AND UPPER(COALESCE(m.`PERMITFLAG`, 'C')) IN ('B', 'C');

INSERT IGNORE INTO `tm_role_module_permit`
(`ROLEID`, `MODULEID`, `TM_CREATETIME`, `TM_CREATER`, `TM_ORGID`, `TM_UPDATETIME`, `TM_UPDATER`)
SELECT 'ROLE_SYSADMIN', m.`MODULEID`, '2026-12-30 09:00:00', 'padmin', 'ROOT',
       '2026-12-30 09:00:00', 'padmin'
FROM `tm_module` m
WHERE m.`SYSID` IN ('GD-ZHFX', 'TICM-ZT')
  AND m.`TM_FLAG` = 'E' AND m.`EFFECTFLAG` = 'E'
  AND UPPER(COALESCE(m.`PERMITFLAG`, 'C')) IN ('A', 'C');

INSERT IGNORE INTO `tm_role_module_permit`
(`ROLEID`, `MODULEID`, `TM_CREATETIME`, `TM_CREATER`, `TM_ORGID`, `TM_UPDATETIME`, `TM_UPDATER`)
SELECT 'ROLE_DUAL', m.`MODULEID`, '2026-12-30 09:00:00', 'padmin', 'ROOT',
       '2026-12-30 09:00:00', 'padmin'
FROM `tm_module` m
WHERE m.`SYSID` IN ('GD-ZHFX', 'TICM-ZT')
  AND m.`TM_FLAG` = 'E' AND m.`EFFECTFLAG` = 'E'
  AND UPPER(COALESCE(m.`PERMITFLAG`, 'C')) IN ('A', 'B', 'C');
