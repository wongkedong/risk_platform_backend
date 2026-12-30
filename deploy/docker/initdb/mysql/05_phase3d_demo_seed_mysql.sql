-- Phase 3D Task 4: idempotent synthetic demo seed for MySQL sandbox.
-- Business date is aligned with sys_date / jxu_sys_date: 2026-12-30.
-- Connects to phase3B_A / phase3C seeds via INSERT IGNORE with fixed primary keys and never
-- overwrites earlier seed rows. All data is synthetic; no legacy stt_* / tag_zjx* tables are used.
SET NAMES utf8mb4;
USE cebrisk;

-- ============================================================
-- 1. Stress-test core page menus and super administrator permits
-- ============================================================
INSERT IGNORE INTO `tm_module`
(`MODULEID`, `MODULENAME`, `FUMODULEID`, `GROUPID`, `SYSID`, `MODULETYPE`, `ORDE`, `ICON`,
 `PERMITTAG`, `PERMITFLAG`, `SHOWFLAG`, `URLPATH`, `ROUTERURL`, `COMPONENTURL`,
 `TM_FLAG`, `EFFECTFLAG`, `LSTMNTUSER`, `LSTMNTDATE`)
VALUES
('STRESSTEST_CONFIG', '压测情景与模板配置', NULL, 'stresstest', 'GD-ZHFX', 'module', 15, 'set-up', 'stresstest:config:view', 'B', 'Y', '/stresstest/config', '/stresstest/config', 'stresstest-config', 'E', 'E', 'padmin', '2026-12-30 09:00:00'),
('STRESSTEST_TASK', '压测任务与进度', NULL, 'stresstest', 'GD-ZHFX', 'module', 16, 'monitor', 'stresstest:task:view', 'B', 'Y', '/stresstest/tasks', '/stresstest/tasks', 'stresstest-tasks', 'E', 'E', 'padmin', '2026-12-30 09:00:00'),
('STRESSTEST_RESULT', '压测结果与解释', NULL, 'stresstest', 'GD-ZHFX', 'module', 17, 'bar-chart', 'stresstest:result:view', 'B', 'Y', '/stresstest/results', '/stresstest/results', 'stresstest-results', 'E', 'E', 'padmin', '2026-12-30 09:00:00');

INSERT IGNORE INTO `tm_role_module_permit`
(`ROLEID`, `MODULEID`, `TM_CREATETIME`, `TM_CREATER`, `TM_ORGID`, `TM_UPDATETIME`, `TM_UPDATER`)
VALUES
('ROLE_ADMIN', 'STRESSTEST_CONFIG', '2026-12-30 09:00:00', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin'),
('ROLE_ADMIN', 'STRESSTEST_TASK', '2026-12-30 09:00:00', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin'),
('ROLE_ADMIN', 'STRESSTEST_RESULT', '2026-12-30 09:00:00', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin');

-- ============================================================
-- 2. st_scenario: 3 synthetic stress scenarios
--    RATE (rate +50bp), CREDIT_SPREAD (spread +80bp), LIQUIDITY (high redemption)
-- ============================================================
INSERT IGNORE INTO `st_scenario`
(`id`, `scenario_code`, `scenario_name`, `scenario_type`, `shock_params_json`, `status`,
 `created_by`, `created_at`, `updated_by`, `updated_at`, `deleted`)
VALUES
(101, 'ST_SCENE_RATE_50BP', '利率+50bp', 'RATE', '{"rateShiftBp": 50}', 'ACTIVE', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 0),
(102, 'ST_SCENE_CREDIT_80BP', '信用利差+80bp', 'CREDIT_SPREAD', '{"creditSpreadBp": 80}', 'ACTIVE', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 0),
(103, 'ST_SCENE_LIQ_REDEEM', '流动性高赎回', 'LIQUIDITY', '{"redemptionRatePct": 20}', 'ACTIVE', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 0);

-- ============================================================
-- 3. st_template: 2 synthetic stress templates (1 default)
-- ============================================================
INSERT IGNORE INTO `st_template`
(`id`, `template_code`, `template_name`, `scenario_ids_json`, `output_indicators_json`,
 `port_ids_json`, `is_default`, `created_by`, `created_at`, `updated_by`, `updated_at`, `deleted`)
VALUES
(201, 'ST_TPL_RATE', '利率+50bp压测模板', '[101]', '["NET_VALUE_FALL_AMT","NET_VALUE_FALL_RATE","FLOW_COMP_IND"]', '["DEMO_PTL_001","DEMO_PTL_002"]', 1, 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 0),
(202, 'ST_TPL_CREDIT', '信用利差+80bp压测模板', '[102]', '["NET_VALUE_FALL_AMT","NET_VALUE_FALL_RATE"]', '["DEMO_PTL_001","DEMO_PTL_002"]', 0, 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 0);

-- ============================================================
-- 4. st_liquidity_coeff: 4 synthetic liquidity conversion / redemption coefficients
-- ============================================================
INSERT IGNORE INTO `st_liquidity_coeff`
(`id`, `asset_class`, `term_bucket`, `conversion_coeff`, `redemption_shock_rate`, `effective_date`,
 `created_by`, `created_at`, `updated_by`, `updated_at`, `deleted`)
VALUES
(301, '利率债', '1Y以内', 0.980000, 0.050000, '2026-12-30', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 0),
(302, '利率债', '1-3Y', 0.950000, 0.100000, '2026-12-30', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 0),
(303, '信用债', '1-3Y', 0.900000, 0.150000, '2026-12-30', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 0),
(304, '权益类', '不限', 0.850000, 0.200000, '2026-12-30', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 0);

-- ============================================================
-- 5. st_task_run: 1 completed historical task instance
--    task_id aligns with ClickHouse TEST_ID = 'ST_DEMO_HIST_001'
-- ============================================================
INSERT IGNORE INTO `st_task_run`
(`id`, `task_id`, `template_snapshot_json`, `scenario_snapshot_json`, `biz_date`,
 `port_ids_json`, `engine_type`, `status`, `progress`, `error_message`, `duration_ms`,
 `created_by`, `created_at`, `updated_by`, `updated_at`, `deleted`)
VALUES
(1001, 'ST_DEMO_HIST_001',
 '{"id":201,"templateCode":"ST_TPL_RATE","templateName":"利率+50bp压测模板","scenarioIds":[101],"outputIndicators":["NET_VALUE_FALL_AMT","NET_VALUE_FALL_RATE","FLOW_COMP_IND"],"portIds":["DEMO_PTL_001","DEMO_PTL_002"]}',
 '{"id":101,"scenarioCode":"ST_SCENE_RATE_50BP","scenarioName":"利率+50bp","scenarioType":"RATE","shockParams":{"rateShiftBp":50}}',
 '2026-12-30', '["DEMO_PTL_001","DEMO_PTL_002"]', 'local-deterministic', 'SUCCEEDED', 100, NULL, 128,
 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 0);
