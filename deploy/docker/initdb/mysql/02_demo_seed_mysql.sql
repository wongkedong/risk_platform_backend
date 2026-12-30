-- Phase 3B_A Task 2: idempotent synthetic demo seed for MySQL sandbox.
-- Demo accounts (sandbox only):
--   padmin / Admin@12345  (super administrator, same key/hash as phase2_task1_auth_seed.sql)
--   demo   / Admin@12345  (normal business test account)
-- Demo mysqld datasource credential stored below is demo-only: root / demo.
-- All data is synthetic; no real customer names, production asset codes or passwords.
SET NAMES utf8mb4;
USE cebrisk;

-- ============================================================
-- 1. Organizations
-- ============================================================
INSERT IGNORE INTO `sys_organ`
(`ORGID`, `ORGTYPE`, `CTYPE`, `BRATTR`, `SUPTOTORG`, `ORGNAME`, `ADDRESS`, `EFFECTFLAG`,
 `CREATEUSER`, `LSTMNTUSER`, `CREATEDATE`, `LSTMNTDATE`)
VALUES
('ROOT', 'M', 'E', 'E', NULL, '演示平台总部', '演示路一号', 'E', 'padmin', 'padmin', '2026-12-30 09:00:00', '2026-12-30 09:00:00'),
('ORG_DEMO', 'M', 'E', 'E', 'ROOT', '演示业务总部', '演示路二号', 'E', 'padmin', 'padmin', '2026-12-30 09:00:00', '2026-12-30 09:00:00'),
('ORG_DEMO_SUB', 'C', 'E', 'E', 'ORG_DEMO', '演示业务分部', '演示路三号', 'E', 'padmin', 'padmin', '2026-12-30 09:00:00', '2026-12-30 09:00:00');

-- ============================================================
-- 2. Users and roles
-- ============================================================
-- BCrypt hash below is the 60-char hash for plain-text demo password Admin@12345.
INSERT IGNORE INTO `sys_users`
(`USERID`, `ORGID`, `USERNAME`, `PASSWORD`, `STATUS`, `ADMINFLAG`, `ERRORTIMES`, `EFFECTFLAG`,
 `CREATEDATE`, `LSTMNTDATE`, `LSTMNTUSER`)
VALUES
('padmin', 'ROOT', '超级管理员', '$2a$10$2oqclenJHBtptA/mcEgaruP0wvGOwiwVq6d/O5nnmafehPrj6cYLK', 1, 'S', 0, 'E', '2026-12-30 09:00:00', '2026-12-30 09:00:00', 'padmin'),
('demo', 'ORG_DEMO', '演示业务员', '$2a$10$2oqclenJHBtptA/mcEgaruP0wvGOwiwVq6d/O5nnmafehPrj6cYLK', 1, 'N', 0, 'E', '2026-12-30 09:00:00', '2026-12-30 09:00:00', 'padmin');

INSERT IGNORE INTO `tm_sys_role`
(`ROLEID`, `ROLENAME`, `ORGID`, `ROLETYPE`, `TMFLAG`, `SHAREFLAG`, `DESCRIPTION`, `LSTMNTDATE`, `LSTMNTUSER`, `EFFECTFLAG`)
VALUES
('ROLE_ADMIN', '演示超级管理员', 'ROOT', 'A', 'E', 'N', '沙箱演示超级管理员角色', '2026-12-30 09:00:00', 'padmin', 'E'),
('ROLE_BIZ', '演示业务角色', 'ORG_DEMO', 'A', 'E', 'N', '沙箱演示普通业务角色', '2026-12-30 09:00:00', 'padmin', 'E');

INSERT IGNORE INTO `tm_sys_userrole`
(`USERID`, `ROLEID`, `LSTMNTDATE`, `LSTMNTUSER`, `EFFECTFLAG`)
VALUES
('padmin', 'ROLE_ADMIN', '2026-12-30 09:00:00', 'padmin', 'E'),
('demo', 'ROLE_BIZ', '2026-12-30 09:00:00', 'padmin', 'E');

-- ============================================================
-- 3. 15 core page menus (GD-ZHFX + TICM-ZT) and role module permits
-- ============================================================
INSERT IGNORE INTO `tm_module`
(`MODULEID`, `MODULENAME`, `FUMODULEID`, `GROUPID`, `SYSID`, `MODULETYPE`, `ORDE`, `ICON`,
 `PERMITTAG`, `PERMITFLAG`, `SHOWFLAG`, `URLPATH`, `ROUTERURL`, `COMPONENTURL`,
 `TM_FLAG`, `EFFECTFLAG`, `LSTMNTUSER`, `LSTMNTDATE`)
VALUES
('DM_DATASOURCE', '数据源管理', NULL, 'datamid', 'TICM-ZT', 'module', 1, 'database', 'datamid:datasource:view', 'B', 'Y', '/datamid/datasources', '/datamid/datasources', 'datamid-datasources', 'E', 'E', 'padmin', '2026-12-30 09:00:00'),
('DM_MODEL', '模型调试与试跑', NULL, 'datamid', 'TICM-ZT', 'module', 2, 'play-circle', 'datamid:model:view', 'B', 'Y', '/datamid/models', '/datamid/models', 'datamid-models', 'E', 'E', 'padmin', '2026-12-30 09:00:00'),
('DM_ETL', 'ETL 插件与跑批', NULL, 'datamid', 'TICM-ZT', 'module', 3, 'deployment-unit', 'datamid:etl:view', 'B', 'Y', '/datamid/etl', '/datamid/etl', 'datamid-etl', 'E', 'E', 'padmin', '2026-12-30 09:00:00'),
('DM_TASK', 'ACL 异步任务监控', NULL, 'datamid', 'TICM-ZT', 'module', 4, 'monitor', 'datamid:task:view', 'B', 'Y', '/datamid/tasks', '/datamid/tasks', 'datamid-tasks', 'E', 'E', 'padmin', '2026-12-30 09:00:00'),
('DM_CACHE', '缓存治理与失效审计', NULL, 'datamid', 'TICM-ZT', 'module', 5, 'clear-cache', 'datamid:cache:view', 'B', 'Y', '/datamid/cache', '/datamid/cache', 'datamid-cache', 'E', 'E', 'padmin', '2026-12-30 09:00:00'),
('MD_PORTFOLIO', '组合主数据', NULL, 'masterdata', 'GD-ZHFX', 'module', 1, 'briefcase', 'md:portfolio:view', 'B', 'Y', '/masterdata/portfolios', '/masterdata/portfolios', 'masterdata-portfolios', 'E', 'E', 'padmin', '2026-12-30 09:00:00'),
('MD_ASSET', '标的主数据', NULL, 'masterdata', 'GD-ZHFX', 'module', 2, 'dollar', 'md:asset:view', 'B', 'Y', '/masterdata/assets', '/masterdata/assets', 'masterdata-assets', 'E', 'E', 'padmin', '2026-12-30 09:00:00'),
('MD_CLASS', '分类维度规则', NULL, 'masterdata', 'GD-ZHFX', 'module', 3, 'hierarchy', 'md:class:view', 'B', 'Y', '/masterdata/classes', '/masterdata/classes', 'masterdata-classes', 'E', 'E', 'padmin', '2026-12-30 09:00:00'),
('MD_LABEL', '标签体系', NULL, 'masterdata', 'GD-ZHFX', 'module', 4, 'tags', 'md:label:view', 'B', 'Y', '/masterdata/labels', '/masterdata/labels', 'masterdata-labels', 'E', 'E', 'padmin', '2026-12-30 09:00:00'),
('MD_BENCHMARK', '基准与曲线', NULL, 'masterdata', 'GD-ZHFX', 'module', 5, 'line-chart', 'md:benchmark:view', 'B', 'Y', '/masterdata/benchmarks', '/masterdata/benchmarks', 'masterdata-benchmarks', 'E', 'E', 'padmin', '2026-12-30 09:00:00'),
('MON_OVERVIEW', '监管概览', NULL, 'monitoring', 'GD-ZHFX', 'module', 6, 'pie-chart', 'monitoring:overview:view', 'B', 'Y', '/monitoring/overview', '/monitoring/overview', 'monitoring-overview', 'E', 'E', 'padmin', '2026-12-30 09:00:00'),
('MON_CONFIG', '指标配置', NULL, 'monitoring', 'GD-ZHFX', 'module', 7, 'sliders', 'monitoring:config:view', 'B', 'Y', '/monitoring/indicators', '/monitoring/indicators', 'monitoring-indicators', 'E', 'E', 'padmin', '2026-12-30 09:00:00'),
('MON_RECTIFY', '整改与监控日志', NULL, 'monitoring', 'GD-ZHFX', 'module', 8, 'alert', 'monitoring:rectify:view', 'B', 'Y', '/monitoring/rectifications', '/monitoring/rectifications', 'monitoring-rectifications', 'E', 'E', 'padmin', '2026-12-30 09:00:00'),
('FIVELEVEL_WORKBENCH', '五级分类工作台', NULL, 'fivelevel', 'GD-ZHFX', 'module', 9, 'award', 'fivelevel:view', 'B', 'Y', '/fivelevel/workbench', '/fivelevel/workbench', 'fivelevel-workbench', 'E', 'E', 'padmin', '2026-12-30 09:00:00'),
('THREELIST_OVERVIEW', '三单管理', NULL, 'threelist', 'GD-ZHFX', 'module', 10, 'list', 'threelist:view', 'B', 'Y', '/threelist/overview', '/threelist/overview', 'threelist-overview', 'E', 'E', 'padmin', '2026-12-30 09:00:00');

-- Super administrator role: all 15 core page modules.
INSERT IGNORE INTO `tm_role_module_permit`
(`ROLEID`, `MODULEID`, `TM_CREATETIME`, `TM_CREATER`, `TM_ORGID`, `TM_UPDATETIME`, `TM_UPDATER`)
VALUES
('ROLE_ADMIN', 'DM_DATASOURCE', '2026-12-30 09:00:00', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin'),
('ROLE_ADMIN', 'DM_MODEL', '2026-12-30 09:00:00', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin'),
('ROLE_ADMIN', 'DM_ETL', '2026-12-30 09:00:00', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin'),
('ROLE_ADMIN', 'DM_TASK', '2026-12-30 09:00:00', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin'),
('ROLE_ADMIN', 'DM_CACHE', '2026-12-30 09:00:00', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin'),
('ROLE_ADMIN', 'MD_PORTFOLIO', '2026-12-30 09:00:00', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin'),
('ROLE_ADMIN', 'MD_ASSET', '2026-12-30 09:00:00', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin'),
('ROLE_ADMIN', 'MD_CLASS', '2026-12-30 09:00:00', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin'),
('ROLE_ADMIN', 'MD_LABEL', '2026-12-30 09:00:00', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin'),
('ROLE_ADMIN', 'MD_BENCHMARK', '2026-12-30 09:00:00', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin'),
('ROLE_ADMIN', 'MON_OVERVIEW', '2026-12-30 09:00:00', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin'),
('ROLE_ADMIN', 'MON_CONFIG', '2026-12-30 09:00:00', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin'),
('ROLE_ADMIN', 'MON_RECTIFY', '2026-12-30 09:00:00', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin'),
('ROLE_ADMIN', 'FIVELEVEL_WORKBENCH', '2026-12-30 09:00:00', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin'),
('ROLE_ADMIN', 'THREELIST_OVERVIEW', '2026-12-30 09:00:00', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin'),
-- Normal business role: business pages only (10 modules).
('ROLE_BIZ', 'MD_PORTFOLIO', '2026-12-30 09:00:00', 'padmin', 'ORG_DEMO', '2026-12-30 09:00:00', 'padmin'),
('ROLE_BIZ', 'MD_ASSET', '2026-12-30 09:00:00', 'padmin', 'ORG_DEMO', '2026-12-30 09:00:00', 'padmin'),
('ROLE_BIZ', 'MD_CLASS', '2026-12-30 09:00:00', 'padmin', 'ORG_DEMO', '2026-12-30 09:00:00', 'padmin'),
('ROLE_BIZ', 'MD_LABEL', '2026-12-30 09:00:00', 'padmin', 'ORG_DEMO', '2026-12-30 09:00:00', 'padmin'),
('ROLE_BIZ', 'MD_BENCHMARK', '2026-12-30 09:00:00', 'padmin', 'ORG_DEMO', '2026-12-30 09:00:00', 'padmin'),
('ROLE_BIZ', 'MON_OVERVIEW', '2026-12-30 09:00:00', 'padmin', 'ORG_DEMO', '2026-12-30 09:00:00', 'padmin'),
('ROLE_BIZ', 'MON_CONFIG', '2026-12-30 09:00:00', 'padmin', 'ORG_DEMO', '2026-12-30 09:00:00', 'padmin'),
('ROLE_BIZ', 'MON_RECTIFY', '2026-12-30 09:00:00', 'padmin', 'ORG_DEMO', '2026-12-30 09:00:00', 'padmin'),
('ROLE_BIZ', 'FIVELEVEL_WORKBENCH', '2026-12-30 09:00:00', 'padmin', 'ORG_DEMO', '2026-12-30 09:00:00', 'padmin'),
('ROLE_BIZ', 'THREELIST_OVERVIEW', '2026-12-30 09:00:00', 'padmin', 'ORG_DEMO', '2026-12-30 09:00:00', 'padmin');

-- ============================================================
-- 4. Unified dictionaries (upms / sys) incl. five-level classification items
-- ============================================================
INSERT IGNORE INTO `tm_sttc_datadict`
(`CLSNO`, `ITEMCODE`, `ORDERNO`, `CNNAME`, `ENNAME`, `REMARK`, `TM_FLAG`, `MNTFLAG`,
 `CREATEDATE`, `CREATEUSER`, `LSTMNTDATE`, `LSTMNTUSER`, `EFFECTFLAG`, `DEFAULTVALUE`)
VALUES
('IND_TYPE', 'LIQUIDITY', 1, '流动性指标', 'LIQUIDITY', '流动性风险指标', 'E', 'Y', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 'padmin', 'E', '1'),
('IND_TYPE', 'CREDIT', 2, '信用指标', 'CREDIT', '信用风险指标', 'E', 'Y', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 'padmin', 'E', NULL),
('IND_TYPE', 'CONCENTRATION', 3, '集中度指标', 'CONCENTRATION', '集中度风险指标', 'E', 'Y', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 'padmin', 'E', NULL),
('IND_TYPE', 'MARKET', 4, '市场指标', 'MARKET', '市场风险指标', 'E', 'Y', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 'padmin', 'E', NULL),
('WARN_LEVEL', 'LOW', 1, '低', 'LOW', '低预警级别', 'E', 'Y', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 'padmin', 'E', '1'),
('WARN_LEVEL', 'MEDIUM', 2, '中', 'MEDIUM', '中预警级别', 'E', 'Y', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 'padmin', 'E', NULL),
('WARN_LEVEL', 'HIGH', 3, '高', 'HIGH', '高预警级别', 'E', 'Y', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 'padmin', 'E', NULL),
('RISK_LEVEL', 'LOW', 1, '低风险', 'LOW', '低风险等级', 'E', 'Y', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 'padmin', 'E', '1'),
('RISK_LEVEL', 'MEDIUM', 2, '中风险', 'MEDIUM', '中风险等级', 'E', 'Y', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 'padmin', 'E', NULL),
('RISK_LEVEL', 'HIGH', 3, '高风险', 'HIGH', '高风险等级', 'E', 'Y', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 'padmin', 'E', NULL),
('LOG_LEVEL', 'INFO', 1, '提示', 'INFO', '监控日志提示级别', 'E', 'Y', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 'padmin', 'E', '1'),
('LOG_LEVEL', 'WARN', 2, '警告', 'WARN', '监控日志警告级别', 'E', 'Y', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 'padmin', 'E', NULL),
('LOG_LEVEL', 'ERROR', 3, '错误', 'ERROR', '监控日志错误级别', 'E', 'Y', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 'padmin', 'E', NULL),
('FIVE_CLASSIFY', 'NORMAL', 1, '正常类', 'NORMAL', '五级分类正常类', 'E', 'Y', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 'padmin', 'E', '1'),
('FIVE_CLASSIFY', 'ATTENTION', 2, '关注类', 'ATTENTION', '五级分类关注类', 'E', 'Y', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 'padmin', 'E', NULL),
('FIVE_CLASSIFY', 'SUBSTANDARD', 3, '次级类', 'SUBSTANDARD', '五级分类次级类', 'E', 'Y', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 'padmin', 'E', NULL),
('FIVE_CLASSIFY', 'DOUBTFUL', 4, '可疑类', 'DOUBTFUL', '五级分类可疑类', 'E', 'Y', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 'padmin', 'E', NULL),
('FIVE_CLASSIFY', 'LOSS', 5, '损失类', 'LOSS', '五级分类损失类', 'E', 'Y', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 'padmin', 'E', NULL),
('PERIOD_REVIEW_RES', '1', 1, '正常类', 'NORMAL', '五级分类复核结果正常类', 'E', 'Y', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 'padmin', 'E', '1'),
('PERIOD_REVIEW_RES', '2', 2, '关注类', 'ATTENTION', '五级分类复核结果关注类', 'E', 'Y', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 'padmin', 'E', NULL),
('PERIOD_REVIEW_RES', '3', 3, '次级类', 'SUBSTANDARD', '五级分类复核结果次级类', 'E', 'Y', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 'padmin', 'E', NULL),
('PERIOD_REVIEW_RES', '4', 4, '可疑类', 'DOUBTFUL', '五级分类复核结果可疑类', 'E', 'Y', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 'padmin', 'E', NULL),
('PERIOD_REVIEW_RES', '5', 5, '损失类', 'LOSS', '五级分类复核结果损失类', 'E', 'Y', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 'padmin', 'E', NULL),
('FUND_SORCE', 'SELF', 1, '自有资金', 'SELF', '资金来源-自有资金', 'E', 'Y', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 'padmin', 'E', '1'),
('FUND_SORCE', 'WM', 2, '理财资金', 'WM', '资金来源-理财资金', 'E', 'Y', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 'padmin', 'E', NULL),
('FUND_SORCE', 'TRUST', 3, '委托资金', 'TRUST', '资金来源-委托资金', 'E', 'Y', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 'padmin', 'E', NULL);

INSERT IGNORE INTO `sys_datadict`
(`DICT_CODE`, `SYSTEM_CODE`, `DICT_CNNAME`, `DICT_ENNAME`, `UPDATE_FLG`, `CREATE_USER`, `CREATE_DEPT`, `CREATE_TIME`, `UPDATE_USER`, `UPDATE_TIME`)
VALUES
('IND_TYPE', 'ALL', '指标类型', 'IND_TYPE', 'N', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('WARN_LEVEL', 'ALL', '预警级别', 'WARN_LEVEL', 'N', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('RISK_LEVEL', 'ALL', '风险等级', 'RISK_LEVEL', 'N', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('LOG_LEVEL', 'ALL', '日志级别', 'LOG_LEVEL', 'N', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('FIVE_CLASSIFY', 'ALL', '五级分类', 'FIVE_CLASSIFY', 'N', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('PERIOD_REVIEW_RES', 'ALL', '五级分类复核结果', 'PERIOD_REVIEW_RES', 'N', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('FUND_SORCE', 'ALL', '资金来源', 'FUND_SORCE', 'N', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00');

INSERT IGNORE INTO `sys_datadict_list`
(`DICT_CODE`, `ITEM_CODE`, `ITEM_VALUE`, `ORDER_NO`, `DEFAULT_VALUE`, `CREATE_USER`, `CREATE_DEPT`, `CREATE_TIME`, `UPDATE_USER`, `UPDATE_TIME`)
VALUES
('IND_TYPE', 'LIQUIDITY', '流动性指标', 1, '1', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('IND_TYPE', 'CREDIT', '信用指标', 2, NULL, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('IND_TYPE', 'CONCENTRATION', '集中度指标', 3, NULL, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('IND_TYPE', 'MARKET', '市场指标', 4, NULL, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('WARN_LEVEL', 'LOW', '低', 1, '1', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('WARN_LEVEL', 'MEDIUM', '中', 2, NULL, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('WARN_LEVEL', 'HIGH', '高', 3, NULL, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('RISK_LEVEL', 'LOW', '低风险', 1, '1', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('RISK_LEVEL', 'MEDIUM', '中风险', 2, NULL, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('RISK_LEVEL', 'HIGH', '高风险', 3, NULL, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('LOG_LEVEL', 'INFO', '提示', 1, '1', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('LOG_LEVEL', 'WARN', '警告', 2, NULL, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('LOG_LEVEL', 'ERROR', '错误', 3, NULL, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('FIVE_CLASSIFY', 'NORMAL', '正常类', 1, '1', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('FIVE_CLASSIFY', 'ATTENTION', '关注类', 2, NULL, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('FIVE_CLASSIFY', 'SUBSTANDARD', '次级类', 3, NULL, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('FIVE_CLASSIFY', 'DOUBTFUL', '可疑类', 4, NULL, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('FIVE_CLASSIFY', 'LOSS', '损失类', 5, NULL, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('PERIOD_REVIEW_RES', '1', '正常类', 1, '1', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('PERIOD_REVIEW_RES', '2', '关注类', 2, NULL, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('PERIOD_REVIEW_RES', '3', '次级类', 3, NULL, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('PERIOD_REVIEW_RES', '4', '可疑类', 4, NULL, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('PERIOD_REVIEW_RES', '5', '损失类', 5, NULL, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('FUND_SORCE', 'SELF', '自有资金', 1, '1', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('FUND_SORCE', 'WM', '理财资金', 2, NULL, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('FUND_SORCE', 'TRUST', '委托资金', 3, NULL, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00');

-- ============================================================
-- 5. Twin platform business dates
-- ============================================================
INSERT IGNORE INTO `sys_date`
(`CUR_DATE`, `SYSTEM_CODE`, `CREATE_USER`, `CREATE_DEPT`, `CREATE_TIME`, `UPDATE_USER`, `UPDATE_TIME`)
VALUES ('2026-12-30 00:00:00', 'ALL', 'padmin', 'ROOT', '2026-12-30 00:00:00', 'padmin', '2026-12-30 00:00:00');

INSERT IGNORE INTO `jxu_sys_date`
(`APP_CODE`, `APP_DATE`, `CREATE_USER`, `CREATE_DEPT`, `CREATE_TIME`, `UPDATE_USER`, `UPDATE_TIME`)
VALUES ('ALL', '2026-12-30 00:00:00', 'padmin', 'ROOT', '2026-12-30 00:00:00', 'padmin', '2026-12-30 00:00:00');

-- ============================================================
-- 6. Datamid datasources and one read-only SQL unit model
-- ============================================================
INSERT IGNORE INTO `jxd_data_source`
(`DATA_SOURCE_ID`, `DATA_SOURCE_NAME`, `DATA_SOURCE_TYPE`, `FILE_TYPE`, `DATA_SOURCE_ADDRESS`, `ACTIVE_FLAG`, `SOURCE_TYPE`)
VALUES
('DS_MYSQL_DEMO', '演示 MySQL 主库', '数据库', 'MySQL', 'mysql:3306/cebrisk', 1, 'ods'),
('DS_CH_DEMO', '演示 ClickHouse 副库', '数据库', 'ClickHouse', 'clickhouse:8123/chdb', 1, 'ods');

INSERT IGNORE INTO `jxd_datamodel_datasource`
(`SEQ_NO`, `DATA_SOURCE_NAME`, `DB_TYPE`, `DB_URL`, `DATA_BASE`, `DB_USER`, `db_pass_code`,
 `MAXCONNE`, `MAXSHARE`, `MINCACHE`, `CREATE_USER`, `CREATE_DEPT`, `CREATE_TIME`, `UPDATE_USER`, `UPDATE_TIME`)
VALUES
('DEMO_MYSQL', '演示 MySQL 主库', 'mysql', 'mysql:3306/cebrisk', 'cebrisk', 'root', 'demo', 8, 4, 0, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('DEMO_CLICKHOUSE', '演示 ClickHouse 副库', 'clickhouse', 'clickhouse:8123/chdb', 'chdb', 'default', '', 4, 2, 0, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00');

INSERT IGNORE INTO `jxd_datamodel_single`
(`MODEL_CODE`, `CLASS_INFO_ID`, `MODEL_NAME`, `IND_LEVEL`, `MODEL_DESC`, `MODEL_TYPE`,
 `READ_DB_TYPE`, `WRITE_DB_TYPE`, `field_id`, `readinfo_id`, `writeinfo_id`, `params_id`,
 `is_append`, `CREATE_USER`, `CREATE_DEPT`, `CREATE_TIME`, `UPDATE_USER`, `UPDATE_TIME`, `bkcol`, `is_bigdata_model`)
VALUES
('DEMO_INDICATOR_LIST', 'CL_DEMO', '演示监控指标只读查询', NULL, '沙箱演示：只读查询监控指标定义列表',
 'SQL', 'mysql', NULL, 'DEMO_FLD', 'DEMO_RI', NULL, NULL, 0,
 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 0, 0);

INSERT IGNORE INTO `jxd_datamodel_readinfo`
(`SEQ_NO`, `READINFO_ID`, `DATASOURCE_ID`, `DBTYPE`, `SQL`, `model_code`)
VALUES
('DEMO_RI_SEQ', 'DEMO_RI', 'DEMO_MYSQL', 'mysql',
 'SELECT IND_ID, IND_NAME, IND_TYPE, SUP_TYPE FROM li_isup_indicator ORDER BY IND_ID', 'DEMO_INDICATOR_LIST');

INSERT IGNORE INTO `jxd_datamodel_field`
(`SEQ_NO`, `FIELD_KEY`, `FIELD_ALIAS`, `FIELD_LABEL`, `FIELD_TYPE`, `FIELD_DESC`, `model_code`, `back_func`, `field_hide`)
VALUES
('DEMO_FLD_1', 'IND_ID', 'IND_ID', '指标编号', 'STRING', '监督指标编号', 'DEMO_INDICATOR_LIST', NULL, 0),
('DEMO_FLD_2', 'IND_NAME', 'IND_NAME', '指标名称', 'STRING', '监督指标名称', 'DEMO_INDICATOR_LIST', NULL, 0),
('DEMO_FLD_3', 'IND_TYPE', 'IND_TYPE', '指标类型', 'STRING', '指标类型编码', 'DEMO_INDICATOR_LIST', NULL, 0),
('DEMO_FLD_4', 'SUP_TYPE', 'SUP_TYPE', '监督类型', 'STRING', '监管或内控', 'DEMO_INDICATOR_LIST', NULL, 0);

-- ============================================================
-- 7. Masterdata: classification tree, labels, benchmark schemes
-- ============================================================
INSERT IGNORE INTO `cjc_class_info`
(`CODE`, `FATHERNODE`, `GROUPLEVEL`, `class_code`, `ORDER_NO`, `TYPE_NAME`, `CREATE_USER`, `CREATE_DEPT`,
 `CREATE_TIME`, `UPDATE_USER`, `UPDATE_TIME`, `TYPE_ENG_NAME`, `TYPE_CODE`, `ACTIVE_FLAG`)
VALUES
('CL_DEMO', NULL, 1, 100, 1, '演示资产分类', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 'DEMO', 1, 1),
('CL_BOND', 'CL_DEMO', 2, 101, 2, '债券类', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 'BOND', 2, 1),
('CL_EQUITY', 'CL_DEMO', 2, 102, 3, '权益类', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 'EQUITY', 2, 1),
('CL_FUND', 'CL_DEMO', 2, 103, 4, '基金类', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 'FUND', 2, 1),
('CL_CASH', 'CL_DEMO', 2, 104, 5, '现金及存款', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 'CASH', 2, 1);

INSERT IGNORE INTO `cjc_class_astrule`
(`RULE_CODE`, `CLASS_CODE`, `RULE_TYPE`, `FIELD_CODE`, `MTD_CODE`, `MTD_PARAMS`, `CREATE_USER`, `CREATE_DEPT`,
 `CREATE_TIME`, `UPDATE_USER`, `UPDATE_TIME`, `RULE_ORDER`, `RULE_TITLE`, `GROUP_ID`)
VALUES
('R_DEMO_001', 'CL_BOND', '01', 'SEC_TYPE', 'EQ', 'BOND', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 1, '债券分类演示规则', 'GRP_DEMO'),
('R_DEMO_002', 'CL_EQUITY', '01', 'SEC_TYPE', 'EQ', 'EQUITY', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 2, '权益分类演示规则', 'GRP_DEMO'),
('R_DEMO_003', 'CL_FUND', '01', 'SEC_TYPE', 'EQ', 'FUND', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 3, '基金分类演示规则', 'GRP_DEMO');

INSERT IGNORE INTO `cjc_class_astrule_logic`
(`CLASS_CODE`, `RULE_LOGIC`, `CREATE_USER`, `CREATE_DEPT`, `CREATE_TIME`, `UPDATE_USER`, `UPDATE_TIME`, `rule_maped_logic`)
VALUES
('CL_BOND', '[{"field":"SEC_TYPE","op":"EQ","value":"BOND"}]', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 'SEC_TYPE=BOND'),
('CL_EQUITY', '[{"field":"SEC_TYPE","op":"EQ","value":"EQUITY"}]', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 'SEC_TYPE=EQUITY'),
('CL_FUND', '[{"field":"SEC_TYPE","op":"EQ","value":"FUND"}]', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 'SEC_TYPE=FUND');

INSERT IGNORE INTO `cjc_class_astrule_sql`
(`TOP_CLASS_CODE`, `BTN_CLASS_CODE`, `TYPE_NAMES`, `SQL_TEXT`)
VALUES
('CL_DEMO', 'CL_BOND', '演示资产分类,债券类', 'SELECT SEC_ID, SEC_NAME, SEC_TYPE FROM dwd_ast_info WHERE SEC_TYPE = ''BOND'''),
('CL_DEMO', 'CL_EQUITY', '演示资产分类,权益类', 'SELECT SEC_ID, SEC_NAME, SEC_TYPE FROM dwd_ast_info WHERE SEC_TYPE = ''EQUITY''');

INSERT IGNORE INTO `cjc_class_info_map`
(`SEQ_NO`, `CLASS_INFO_ID`, `RELATED_ID`, `RELATED_TYPE`, `CREATE_USER`, `CREATE_DEPT`, `CREATE_TIME`, `UPDATE_USER`, `UPDATE_TIME`)
VALUES
('CIM_DEMO_001', 'CL_DEMO', 'CL_BOND', 1, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('CIM_DEMO_002', 'CL_DEMO', 'CL_EQUITY', 1, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00');

INSERT IGNORE INTO `cjc_class_data_role`
(`SEQ_NO`, `DATA_ROLE_ID`, `CLASS_CODE`, `CLASS_TYPE`, `CREATE_USER`, `CREATE_DEPT`, `CREATE_TIME`, `UPDATE_USER`, `UPDATE_TIME`)
VALUES
('CDR_DEMO_001', 'ROLE_BIZ', 'CL_BOND', 1, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('CDR_DEMO_002', 'ROLE_BIZ', 'CL_EQUITY', 1, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00');

INSERT IGNORE INTO `cjc_class_data_user`
(`SEQ_NO`, `USER_ID`, `PORT_ID`, `CREATE_USER`, `CREATE_DEPT`, `CREATE_TIME`, `UPDATE_USER`, `UPDATE_TIME`)
VALUES
('CDU_DEMO_001', 'demo', 'DEMO_PTL_001', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('CDU_DEMO_002', 'padmin', 'DEMO_PTL_002', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00');

INSERT IGNORE INTO `cjc_class_report_map`
(`REPORT_ID`, `CLASS_CODE`, `REPORT_NAME`, `REPORT_PARAMS`, `CREATE_USER`, `CREATE_DEPT`, `CREATE_TIME`, `UPDATE_USER`, `UPDATE_TIME`, `ORDER_NO`)
VALUES
('RPT_DEMO_001', 'CL_BOND', '演示债券分析报表', '{}', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 1),
('RPT_DEMO_002', 'CL_EQUITY', '演示权益分析报表', '{}', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 2);

INSERT IGNORE INTO `cjc_ast_typename_map`
(`TOP_CLASS_CODE`, `BTN_CLASS_CODE`, `SEC_ID`, `CLASS_NAMES`, `CREATE_USER`, `CREATE_DEPT`, `CREATE_TIME`, `UPDATE_USER`, `UPDATE_TIME`)
VALUES
('CL_DEMO', 'CL_BOND', 'DEMO_AST_001', '演示资产分类,债券类', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('CL_DEMO', 'CL_EQUITY', 'DEMO_AST_003', '演示资产分类,权益类', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00');

INSERT IGNORE INTO `sys_field_mapper`
(`TABLE_CODE`, `TABLE_CODE_ALIAS`, `FIELD_CODE`, `FIELD_NAME`, `RULE_TYPE`, `TEXT_TYPE`, `TEXT_TYPE_LENGTH`, `VALUE_MAPPER`, `URL_METHOD`, `CALC_METHOD`, `CREATE_USER`, `CREATE_DEPT`, `CREATE_TIME`, `UPDATE_USER`, `UPDATE_TIME`)
VALUES
('dwd_ast_info', 'a', 'SEC_TYPE', '证券大类', '01', '01', 50, 'ASSET_TYPE', 'GET', 'EQ', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('dwd_ast_info', 'a', 'SEC_NAME', '证券全称', '03', '01', 100, NULL, 'GET', 'LIKE', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('dwd_ast_info', 'a', 'RISK_RATING', '风险评级', '01', '01', 20, 'RISK_LEVEL', 'GET', 'EQ', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00');

INSERT IGNORE INTO `cjc_label_info`
(`LABEL_ID`, `LABEL_NAME`, `LABEL_DESC`, `LABEL_TYPE`, `LABEL_SOURCE_TABLE`, `LABEL_SOURCE_NAME`, `LABEL_DYNAMIC`, `SORT_ORDER`, `DATE_DIM`, `LABEL_GROUP_NO`)
VALUES
('LBL_DEMO_001', '演示资产大类', '按资产证券大类分类的演示例标签', 'ATTRIBUTE', 'dwd_ast_info', '资产主数据', '0', 1, 'VDATE', 'GRP_DEMO'),
('LBL_DEMO_002', '演示风险等级', '按风险评级分类的演示例标签', 'ATTRIBUTE', 'dwd_ast_info', '资产主数据', '0', 2, 'VDATE', 'GRP_DEMO'),
('LBL_DEMO_003', '演示市场市值', '按市值计算的演示例指标标签', 'METRIC', 'dwd_ast_info', '资产主数据', '1', 3, 'VDATE', 'GRP_DEMO'),
('LBL_DEMO_004', '演示估值日期', '演示估值日期标签', 'DATE', 'dwd_ast_info', '资产主数据', '0', 4, 'VDATE', 'GRP_DEMO');

INSERT IGNORE INTO `cjc_label_attr_cfg`
(`seq_no`, `related_label_id`, `label_decimal`, `label_numdate_type`, `label_width`, `label_num_type`, `label_desc`)
VALUES
('LAC_DEMO_001', 'LBL_DEMO_001', '0', 'YYYY-MM-DD', '120', 'TEXT', '演示资产大类显示配置'),
('LAC_DEMO_002', 'LBL_DEMO_002', '0', 'YYYY-MM-DD', '100', 'TEXT', '演示风险等级显示配置'),
('LAC_DEMO_003', 'LBL_DEMO_003', '2', 'YYYY-MM-DD', '140', 'NUMBER', '演示市场市值显示配置'),
('LAC_DEMO_004', 'LBL_DEMO_004', '0', 'YYYY-MM-DD', '100', 'DATE', '演示估值日期显示配置');

INSERT IGNORE INTO `cjc_label_params_ctrl`
(`SEQ_NO`, `PARAM_NAME`, `PARAM_DESC`, `PARAM_TYPE`, `PARAM_CODE`, `CREATE_USER`, `CREATE_DEPT`, `CREATE_TIME`, `UPDATE_USER`, `UPDATE_TIME`)
VALUES
('LPC_DEMO_001', 'VDATE', '估值日期', 'DATE', 'VDATE', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('LPC_DEMO_002', 'PORT_ID', '组合代码', 'STRING', 'PORT_ID', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00');

INSERT IGNORE INTO `cjc_label_params`
(`SEQ_NO`, `PARAM_CTRL`, `IND_ID`, `FIELD_NAME`, `PARAM_DESC`, `PARAM`, `CREATE_USER`, `CREATE_DEPT`, `CREATE_TIME`, `UPDATE_USER`, `UPDATE_TIME`, `SOURCE_TABLE`, `REQUIRE`, `CALC_METHOD`, `LABEL_DYNAMIC`)
VALUES
('LP_DEMO_001', 'LPC_DEMO_001', 'LBL_DEMO_001', 'VDATE', '估值日期', 'DATE', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 'dwd_ast_info', '否', 'EQ', '0'),
('LP_DEMO_002', 'LPC_DEMO_002', 'LBL_DEMO_002', 'PORT_ID', '组合代码', 'STRING', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 'dwd_ast_info', '否', 'EQ', '0'),
('LP_DEMO_003', 'LPC_DEMO_001', 'LBL_DEMO_003', 'VDATE', '估值日期', 'DATE', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 'dwd_ast_info', '是', 'EQ', '1'),
('LP_DEMO_004', 'LPC_DEMO_001', 'LBL_DEMO_004', 'VDATE', '日期筛选', 'DATE', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 'dwd_ast_info', '否', 'EQ', '0');

INSERT IGNORE INTO `cjc_label_sat_field`
(`SEQ_NO`, `BUS_TYPE`, `FIELD`, `ALGO`, `ALGO_PARAMS`, `CREATE_USER`, `CREATE_DEPT`, `CREATE_TIME`, `UPDATE_USER`, `UPDATE_TIME`, `ALGO_TYPE`)
VALUES
('LSF_DEMO_001', 'ASSET', 'SEC_TYPE', 'COUNT', '{}', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '01'),
('LSF_DEMO_002', 'ASSET', 'INIT_NET_ASSET', 'SUM', '{}', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '01');

INSERT IGNORE INTO `benchmark_scheme`
(`seqno`, `scheme_name`, `class_code`, `effective_date`, `effect_flag`, `CREATE_USER`, `CREATE_DEPT`, `CREATE_TIME`, `UPDATE_USER`, `UPDATE_TIME`)
VALUES
('BS_DEMO_001', '演示债券基准方案', 'CL_BOND', '2026-01-01', 1, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('BS_DEMO_002', '演示权益基准方案', 'CL_EQUITY', '2026-01-01', 1, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('BS_DEMO_003', '演示综合基准方案', 'CL_DEMO', '2026-12-30', 1, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00');

INSERT IGNORE INTO `benchmark_effective_date`
(`seqno`, `scheme_seqno`, `effective_date`, `is_initial`, `CREATE_USER`, `CREATE_DEPT`, `CREATE_TIME`, `UPDATE_USER`, `UPDATE_TIME`)
VALUES
('BED_DEMO_001', 'BS_DEMO_001', '2026-01-01', 1, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('BED_DEMO_001B', 'BS_DEMO_001', '2026-12-30', 0, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('BED_DEMO_002', 'BS_DEMO_002', '2026-01-01', 1, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('BED_DEMO_003', 'BS_DEMO_003', '2026-12-30', 1, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00');

INSERT IGNORE INTO `benchmark_config`
(`seqno`, `effective_date_seqno`, `class_code`, `parent_class_code`, `weight`, `benchmark_type`, `benchmark_id`, `benchmark_value`, `term_point`, `bp`, `is_edited`, `CREATE_USER`, `CREATE_DEPT`, `CREATE_TIME`, `UPDATE_USER`, `UPDATE_TIME`)
VALUES
('BCFG_DEMO_001', 'BED_DEMO_001', 'CL_BOND', 'CL_DEMO', 100, '01', 'IDX_DEMO_001', NULL, NULL, 5, 1, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('BCFG_DEMO_002', 'BED_DEMO_001B', 'CL_BOND', 'CL_DEMO', 60, '01', 'IDX_DEMO_001', NULL, NULL, 0, 1, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('BCFG_DEMO_003', 'BED_DEMO_001B', 'CL_BOND', 'CL_DEMO', 40, '02', 'RATE_DEMO_001', NULL, NULL, 0, 1, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('BCFG_DEMO_004', 'BED_DEMO_002', 'CL_EQUITY', 'CL_DEMO', 100, '01', 'IDX_DEMO_002', NULL, NULL, 0, 1, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('BCFG_DEMO_005', 'BED_DEMO_003', 'CL_DEMO', 'CL_DEMO', 100, '04', NULL, 3.5, NULL, 0, 1, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00');

INSERT IGNORE INTO `invest_pool_list_log`
(`ID`, `GROUP_ID`, `OP_DATE`, `SEC_NAME`, `SEC_ID`, `INPUT_TYPE`, `OPERATE_PS`, `CREATE_USER`, `CREATE_DEPT`, `CREATE_TIME`, `UPDATE_USER`, `UPDATE_TIME`)
VALUES
(9001, 'GRP_DEMO_001', '2026-12-30 09:00:00', '演示国债001', 'DEMO_AST_001', '手工', '移入', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
(9002, 'GRP_DEMO_001', '2026-12-30 09:00:00', '演示股票003', 'DEMO_AST_003', '手工', '移入', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
(9003, 'GRP_DEMO_002', '2026-12-30 09:00:00', '演示基金004', 'DEMO_AST_004', '手工', '不变', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00');

-- ============================================================
-- 8. Monitoring MySQL samples: indicators, params, portfolios, rules, rectify, logs
-- ============================================================
INSERT IGNORE INTO `li_isup_indicator`
(`IND_ID`, `IND_NAME`, `IND_TYPE`, `EXPR`, `SUP_TYPE`, `TIME_POINT`, `SUP_FREQUENCY`, `SUP_DIRECTION`,
 `WARN_COND`, `APPROVE_COND`, `FOUL_COND`, `IS_ADJUST`, `ADJUST`, `IS_ENABLED`, `MEMO`,
 `CREATE_USER`, `CREATE_DEPT`, `CREATE_TIME`, `UPDATE_USER`, `UPDATE_TIME`, `IS_EXCP_WHEN_DIV_ZERO`,
 `COMPARE_DAYS`, `IS_DISPLAY_ORIGINAL`, `STATUS`, `li_ind_label`, `INDEX_STYLE_CLASSIFY`, `RISK_CATE`,
 `METRIC_PROP`, `METRIC_FREQ`, `LEAD_MANAGE`, `RESPONSIBLE_DEPART`, `REGULATORY_REQUIRE`, `DECIMAL_METHOD`, `IND_NUMBER`)
VALUES
('IND_DEMO_001', '演示流动性覆盖率', 'LIQUIDITY', 'SELECT 85.5', 'SUPERVISION', '日终', '日终', '不超限', '>80', '>90', '>100', '否', 0, '是', '演示流动性指标', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '否', 1, '是', 'E', '演示标签A', '流动性', '流动性风险', '监管指标', '日终', '风险管理部', '资产管理部', '演示监管要求', '四舍五入', 'DEMO-IND-001'),
('IND_DEMO_002', '演示信用集中度', 'CREDIT', 'SELECT 91.2', 'SUPERVISION', '日终', '日终', '不超限', '>80', '>90', '>100', '否', 0, '是', '演示信用指标', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '否', 1, '是', 'E', '演示标签B', '信用', '信用风险', '监管指标', '日终', '风险管理部', '资产管理部', '演示监管要求', '四舍五入', 'DEMO-IND-002'),
('IND_DEMO_003', '演示单一资产占比', 'CONCENTRATION', 'SELECT 105.8', 'INTERNAL', '日终', '日终', '不超限', '>85', '>95', '>100', '否', 0, '是', '演示集中度指标', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '否', 1, '是', 'E', '演示标签C', '集中度', '集中度风险', '内控指标', '日终', '风险管理部', '资产管理部', '演示内控要求', '四舍五入', 'DEMO-IND-003'),
('IND_DEMO_004', '演示组合杠杆率', 'MARKET', 'SELECT 35.0', 'INTERNAL', '日终', '日终', '不超限', '>80', '>90', '>100', '否', 0, '是', '演示市场指标', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '否', 1, '是', 'E', '演示标签D', '市场', '市场风险', '内控指标', '日终', '风险管理部', '资产管理部', '演示内控要求', '四舍五入', 'DEMO-IND-004');

INSERT IGNORE INTO `li_isup_indicator_para`
(`PARA_CODE`, `PARA_NAME`, `IS_FORBID`, `FORBID_ENUM`, `CREATE_USER`, `CREATE_DEPT`, `CREATE_TIME`,
 `UPDATE_USER`, `UPDATE_TIME`, `MODEL_CODE`, `MODEL_VALUE`, `IS_UP_REDIS`, `PARAM_DATA_TYPE`)
VALUES
('PARA_DEMO_001', '演示流动性阈值参数', '否', '["禁投","可投"]', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 'MODEL_DEMO_A', '100', 'N', 'DECIMAL'),
('PARA_DEMO_002', '演示信用阈值参数', '是', '["禁投","可投"]', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 'MODEL_DEMO_B', '100', 'N', 'DECIMAL'),
('PARA_DEMO_003', '演示集中度阈值参数', '否', '["关注","禁投"]', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 'MODEL_DEMO_C', '95', 'Y', 'DECIMAL'),
('PARA_DEMO_004', '演示杠杆率阈值参数', '否', '["审批","违规"]', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 'MODEL_DEMO_D', '90', 'Y', 'STRING');

INSERT IGNORE INTO `li_isup_indicator_para_dtl`
(`PARA_CODE`, `PARA_GRANULARITY`, `PARA_DISPLAY_TYPE`, `CONTENT`, `REDIS_FIELD`, `IS_FRESH_CAN_TRD`,
 `CREATE_USER`, `CREATE_DEPT`, `CREATE_TIME`, `UPDATE_USER`, `UPDATE_TIME`)
VALUES
('PARA_DEMO_001', '日终', 'SQL', 'SELECT 80', 'demo:ind:001', '是', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('PARA_DEMO_002', '日终', 'SQL', 'SELECT 90', 'demo:ind:002', '是', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('PARA_DEMO_003', '实占', 'FIX', '95', 'demo:ind:003', '否', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('PARA_DEMO_004', '预占', 'FIX', '90', 'demo:ind:004', '否', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00');

INSERT IGNORE INTO `li_isup_fix_recode`
(`PARA_CODE`, `CONTENT`, `VALID_DATE`, `NOTIFY_DATE`, `CREATE_USER`, `CREATE_DEPT`, `CREATE_TIME`, `UPDATE_USER`, `UPDATE_TIME`)
VALUES
('PARA_DEMO_001', '80', '2026-12-30 00:00:00', '2026-12-30 09:00:00', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('PARA_DEMO_002', '90', '2026-12-30 00:00:00', '2026-12-30 09:00:00', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('PARA_DEMO_003', '95', '2026-12-30 00:00:00', '2026-12-30 09:00:00', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00');

INSERT IGNORE INTO `li_portfolio_indicator`
(`PORTFOLIO_ID`, `IND_ID`, `PORTFOLIO_LEVEL`, `START_DATE`, `END_DATE`, `CREATE_USER`, `CREATE_DEPT`,
 `CREATE_TIME`, `UPDATE_USER`, `UPDATE_TIME`, `CAPITAL_SOURCE`, `INPUT_TYPE`)
VALUES
('DEMO_PTL_001', 'IND_DEMO_001', '单组合', '2026-01-01 00:00:00', NULL, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '自有资金', '手工'),
('DEMO_PTL_002', 'IND_DEMO_002', '单组合', '2026-01-01 00:00:00', NULL, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '理财资金', '手工'),
('DEMO_PTL_003', 'IND_DEMO_003', '单组合', '2026-01-01 00:00:00', NULL, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '自有资金', '手工'),
('DEMO_PTL_005', 'IND_DEMO_001', '单组合', '2026-01-01 00:00:00', NULL, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '委托资金', '手工');

INSERT IGNORE INTO `li_portfolio_package`
(`PTL_BAG_ID`, `PTL_BAG_NAME`, `CREATE_USER`, `CREATE_DEPT`, `CREATE_TIME`, `UPDATE_USER`, `UPDATE_TIME`)
VALUES
('DEMO_BAG_001', '演示组合包一', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('DEMO_BAG_002', '演示组合包二', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('DEMO_BAG_003', '演示组合包三', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00');

INSERT IGNORE INTO `li_portfolio_package_dtl`
(`PTL_BAG_ID`, `PORTFOLIO_ID`, `CREATE_USER`, `CREATE_DEPT`, `CREATE_TIME`, `UPDATE_USER`, `UPDATE_TIME`, `INPUT_TYPE`)
VALUES
('DEMO_BAG_001', 'DEMO_PTL_001', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '手工'),
('DEMO_BAG_001', 'DEMO_PTL_002', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '手工'),
('DEMO_BAG_002', 'DEMO_PTL_003', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '手工'),
('DEMO_BAG_003', 'DEMO_PTL_004', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '手工');

INSERT IGNORE INTO `li_rule_info`
(`RULE_ID`, `RULE_NAME`, `CREATE_USER`, `CREATE_DEPT`, `CREATE_TIME`, `UPDATE_USER`, `UPDATE_TIME`)
VALUES
('RULE_DEMO_001', '演示自动关联规则一', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('RULE_DEMO_002', '演示自动关联规则二', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00');

INSERT IGNORE INTO `li_rule_indicator`
(`RULE_ID`, `IND_ID`, `CREATE_USER`, `CREATE_DEPT`, `CREATE_TIME`, `UPDATE_USER`, `UPDATE_TIME`)
VALUES
('RULE_DEMO_001', 'IND_DEMO_001', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('RULE_DEMO_001', 'IND_DEMO_002', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('RULE_DEMO_002', 'IND_DEMO_003', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00');

INSERT IGNORE INTO `li_rule_pool_config`
(`RULE_ID`, `CLASSIFY_DIMENSION`, `CLASSIFY_DIMENSION_VAL`, `LINK_SIGN`, `PARAM_NUM`, `CREATE_USER`, `CREATE_DEPT`, `CREATE_TIME`, `UPDATE_USER`, `UPDATE_TIME`)
VALUES
('RULE_DEMO_001', 'INDUSTRY', '银行,证券', ',', 1, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('RULE_DEMO_001', 'RATING', 'AAA,AA', ',', 2, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('RULE_DEMO_002', 'ASSET_TYPE', '债券,基金', ',', 1, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00');

INSERT IGNORE INTO `li_ptl_param_pool_config`
(`PTL_BAG_ID`, `CLASSIFY_DIMENSION`, `CLASSIFY_DIMENSION_VAL`, `LINK_SIGN`, `PARAM_NUM`, `CREATE_USER`, `CREATE_DEPT`, `CREATE_TIME`, `UPDATE_USER`, `UPDATE_TIME`)
VALUES
('DEMO_BAG_001', 'INDUSTRY', '银行,证券', ',', 1, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('DEMO_BAG_001', 'RATING', 'AAA,AA', ',', 2, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('DEMO_BAG_002', 'ASSET_TYPE', '债券,基金', ',', 1, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00');

INSERT IGNORE INTO `li_specific_asset_type`
(`SPECIFIC_ID`, `BRANCH`, `TYPE_1`, `TYPE_2`, `TYPE_3`, `TYPE_4`, `FINPROD_ID`, `IS_BADASSET`,
 `IS_UNLISTEDEQUITY`, `IS_REGULATION`, `CREATE_USER`, `CREATE_DEPT`, `CREATE_TIME`, `UPDATE_USER`, `UPDATE_TIME`,
 `IS_CREDIT_ASSET`, `IS_FLOW_LIMITED`, `IS_EARLY_WITHDRAWALS`)
VALUES
('SPEC_DEMO_001', 1, '固定收益', '债券', '国债', '标准资产', 'DEMO_AST_001', '否', '否', '否', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '否', '否', 'N'),
('SPEC_DEMO_002', 1, '权益', '股票', '主板', '标准资产', 'DEMO_AST_003', '否', '否', '否', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '否', '是', 'N'),
('SPEC_DEMO_003', 2, '固定收益', '基金', '货币基金', '标准资产', 'DEMO_AST_004', '否', '否', '否', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '否', '否', 'Y');

INSERT IGNORE INTO `li_isup_rectify`
(`SEQ_NO`, `RECTIFY_ID`, `RECTIFY_NAME`, `CREATE_USER`, `CREATE_TIME`, `UPDATE_USER`, `UPDATE_TIME`, `INPUT_TYPE`)
VALUES
('RECT_DEMO_001', 'RID_DEMO_001', '演示整改单-流动性指标', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '手工'),
('RECT_DEMO_002', 'RID_DEMO_002', '演示整改单-信用指标', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '手工'),
('RECT_DEMO_003', 'RID_DEMO_003', '演示整改单-集中度指标', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '手工');

INSERT IGNORE INTO `li_isup_rectify_det`
(`SEQ_NO`, `SN`, `RECTIFY_ID`, `issue_type`, `issue_source`, `ISSUE_TEXT`, `RECTIFY_PLAN`, `RECTIFY_START_DATE`,
 `RECTIFY_END_DATE`, `RECTIFY_PLAN_IMPL`, `IS_RECTIFY`, `RECTIFY_CONTACT`, `PROOF_MATERIAL`, `evaluate_sec`,
 `IS_RECOGNIZED`, `SUPERVISION_OPTION`, `CREATE_USER`, `CREATE_TIME`, `UPDATE_USER`, `UPDATE_TIME`, `INPUT_TYPE`)
VALUES
('RECT_DET_001', '1', 'RID_DEMO_001', '流动性', '系统监测', '演示流动性覆盖率接近预警线', '调整资产期限结构', '2026-12-30', '2027-01-15', '已完成初步调整', '否', '演示联系人甲', '演示整改材料一', '演示评估部门', '否', '持续跟踪', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '手工'),
('RECT_DET_002', '2', 'RID_DEMO_001', '流动性', '系统监测', '演示高流动性资产占比偏低', '补充高流动性资产', '2026-12-30', '2027-01-20', '已提交计划', '否', '演示联系人乙', '演示整改材料二', '演示评估部门', '否', '按计划推进', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '手工'),
('RECT_DET_003', '1', 'RID_DEMO_002', '信用', '系统监测', '演示信用集中度超过预警线', '压降单一主体敞口', '2026-12-30', '2027-01-10', '已完成压降', '是', '演示联系人丙', '演示整改材料三', '演示评估部门', '是', '确认整改完成', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '手工'),
('RECT_DET_004', '2', 'RID_DEMO_002', '信用', '系统监测', '演示低评级债券占比偏高', '优化信用债评级结构', '2026-12-30', '2027-01-25', '推进中', '否', '演示联系人丁', '演示整改材料四', '演示评估部门', '否', '持续跟踪', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '手工'),
('RECT_DET_005', '1', 'RID_DEMO_003', '集中度', '系统监测', '演示单一资产占比超过违规线', '分散单一资产投资', '2026-12-30', '2027-01-30', '已启动分散化', '否', '演示联系人戊', '演示整改材料五', '演示评估部门', '否', '立即整改', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '手工');

INSERT IGNORE INTO `remind_event_list`
(`PRIMARY_KEY_ID`, `ID`, `REMIND_EVENT`, `REMIND_USER`, `REMIND_DEPT`, `EVENT_STATUS`, `CREATE_USER`, `CREATE_DEPT`, `CREATE_TIME`, `UPDATE_USER`, `UPDATE_TIME`, `INPUT_TYPE`)
VALUES
(9001, 'REMIND_DEMO_001', '演示待办事件一', 'demo', 'ORG_DEMO', '待处理', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '手工'),
(9002, 'REMIND_DEMO_002', '演示待办事件二', 'demo', 'ORG_DEMO', '处理中', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '手工'),
(9003, 'REMIND_DEMO_003', '演示待办事件三', 'padmin', 'ROOT', '已完成', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '手工');

INSERT IGNORE INTO `li_isup_log`
(`LOG_ID`, `FUNCTION_ID`, `PORTFOLIO_ID`, `IND_ID`, `LOG_LVL`, `MESSAGE`, `LOG_TIME`,
 `CREATE_USER`, `CREATE_DEPT`, `CREATE_TIME`, `UPDATE_USER`, `UPDATE_TIME`)
VALUES
('LOG_DEMO_001', 'MONITOR_RUN', 'DEMO_PTL_001', 'IND_DEMO_001', 'INFO', '演示监控任务执行完成', '2026-12-30 09:10:00', 'padmin', 'ROOT', '2026-12-30 09:10:00', 'padmin', '2026-12-30 09:10:00'),
('LOG_DEMO_002', 'MONITOR_RUN', 'DEMO_PTL_002', 'IND_DEMO_002', 'WARN', '演示监控指标触发预警', '2026-12-30 09:11:00', 'padmin', 'ROOT', '2026-12-30 09:11:00', 'padmin', '2026-12-30 09:11:00'),
('LOG_DEMO_003', 'MONITOR_RUN', 'DEMO_PTL_003', 'IND_DEMO_003', 'ERROR', '演示监控指标触发违规', '2026-12-30 09:12:00', 'padmin', 'ROOT', '2026-12-30 09:12:00', 'padmin', '2026-12-30 09:12:00'),
('LOG_DEMO_004', 'MONITOR_RUN', 'DEMO_PTL_004', 'IND_DEMO_004', 'INFO', '演示监控任务执行完成', '2026-12-30 09:13:00', 'padmin', 'ROOT', '2026-12-30 09:13:00', 'padmin', '2026-12-30 09:13:00'),
('LOG_DEMO_005', 'MONITOR_RUN', 'DEMO_PTL_005', 'IND_DEMO_001', 'WARN', '演示监控指标触发预警', '2026-12-30 09:14:00', 'padmin', 'ROOT', '2026-12-30 09:14:00', 'padmin', '2026-12-30 09:14:00');
