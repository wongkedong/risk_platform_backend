-- Phase 3C Task 4: idempotent synthetic demo seed for MySQL sandbox.
-- Business date is aligned with sys_date / jxu_sys_date: 2026-12-30.
-- Connects to phase3B_A 02_demo_seed_mysql.sql via INSERT IGNORE with fixed primary keys
-- and never overwrites Phase 1～3B seed rows. All data is synthetic.
SET NAMES utf8mb4;
USE cebrisk;

-- ============================================================
-- 1. Phase 3C core page menus and super administrator permits
-- ============================================================
INSERT IGNORE INTO `tm_module`
(`MODULEID`, `MODULENAME`, `FUMODULEID`, `GROUPID`, `SYSID`, `MODULETYPE`, `ORDE`, `ICON`,
 `PERMITTAG`, `PERMITFLAG`, `SHOWFLAG`, `URLPATH`, `ROUTERURL`, `COMPONENTURL`,
 `TM_FLAG`, `EFFECTFLAG`, `LSTMNTUSER`, `LSTMNTDATE`)
VALUES
('PERFORMANCE_WINRATE', '组合绩效与胜率分析', NULL, 'performance', 'GD-ZHFX', 'module', 11, 'line-chart', 'performance:winrate:view', 'B', 'Y', '/performance/winrate', '/performance/winrate', 'performance-winrate', 'E', 'E', 'padmin', '2026-12-30 09:00:00'),
('PERFORMANCE_ATTRIBUTION', '收益分解与归因', NULL, 'performance', 'GD-ZHFX', 'module', 12, 'pie-chart', 'performance:attribution:view', 'B', 'Y', '/performance/attribution', '/performance/attribution', 'performance-attribution', 'E', 'E', 'padmin', '2026-12-30 09:00:00'),
('PERFORMANCE_GROUP', '同业竞争组对比', NULL, 'performance', 'GD-ZHFX', 'module', 13, 'team', 'performance:group:view', 'B', 'Y', '/performance/competition-groups', '/performance/competition-groups', 'performance-competition-groups', 'E', 'E', 'padmin', '2026-12-30 09:00:00'),
('PERFORMANCE_REPORT', '组合报告工作台', NULL, 'performance', 'GD-ZHFX', 'module', 14, 'document', 'performance:report:view', 'B', 'Y', '/performance/reports', '/performance/reports', 'performance-reports', 'E', 'E', 'padmin', '2026-12-30 09:00:00');

INSERT IGNORE INTO `tm_role_module_permit`
(`ROLEID`, `MODULEID`, `TM_CREATETIME`, `TM_CREATER`, `TM_ORGID`, `TM_UPDATETIME`, `TM_UPDATER`)
VALUES
('ROLE_ADMIN', 'PERFORMANCE_WINRATE', '2026-12-30 09:00:00', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin'),
('ROLE_ADMIN', 'PERFORMANCE_ATTRIBUTION', '2026-12-30 09:00:00', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin'),
('ROLE_ADMIN', 'PERFORMANCE_GROUP', '2026-12-30 09:00:00', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin'),
('ROLE_ADMIN', 'PERFORMANCE_REPORT', '2026-12-30 09:00:00', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin');

-- ============================================================
-- 2. user_scale_config: 3 synthetic scale bucket configurations
--    (explicit IDs keep the seed idempotent; 6 mandatory columns filled)
-- ============================================================
INSERT IGNORE INTO `user_scale_config`
(`ID`, `USER_ID`, `CONFIG_NAME`, `INTERVAL_TYPE`, `THRESHOLDS`, `BUCKETING_RESULT`,
 `CREATE_USER`, `CREATE_DEPT`, `CREATE_TIME`, `UPDATE_USER`, `UPDATE_TIME`)
VALUES
(41, 'padmin', '演示规模分档-产品规模', '左开右闭', '["100","500","1000"]', '["≤100","100-500","500-1000",">1000"]', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
(42, 'padmin', '演示规模分档-组合规模', '左开右闭', '["200","800"]', '["≤200","200-800",">800"]', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
(43, 'padmin', '演示规模分档-同业规模', '左开右闭', '["50","300"]', '["≤50","50-300",">300"]', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00');

-- ============================================================
-- 3. tm_campisi_mapping: 3 synthetic Campisi decision mappings (MySQL source)
-- ============================================================
INSERT IGNORE INTO `tm_campisi_mapping`
(`FC_TYPE`, `LEVEL1_MODULE_CODE`, `LEVEL2_SECTION_NAME`, `LEVEL2_MODULE_CODE`, `RATE_CLASS`,
 `DECISION_RULES`, `YIELD_NAME`, `YIELD_CODE`, `NO_RISK_YIELD_NAME`, `NO_RISK_YIELD_CODE`,
 `LEVEL1_SECTION_NAME`)
VALUES
('利率债', 'L1_RATE', '国债', 'L2_GOV', 'AAA', 'RATE_CLASS=AAA AND TERM<=3', '中债国债收益率曲线', 'YC_GOV_AAA', '中债国开收益率曲线', 'RF_GOV_001', '债券'),
('利率债', 'L1_RATE', '国债', 'L2_GOV', 'AAA', 'RATE_CLASS=AAA AND TERM>3', '中债国债收益率曲线', 'YC_GOV_AAA_LONG', '中债国开收益率曲线', 'RF_GOV_002', '债券'),
('信用债', 'L1_CREDIT', '金融债', 'L2_FIN', 'AAA', 'RATE_CLASS=AAA AND FC_TYPE=FIN', '中债金融债收益率曲线', 'YC_FIN_AAA', '中债国债收益率曲线', 'RF_GOV_001', '债券');

-- ============================================================
-- 4. ptl_panel_info: 2 synthetic report panels (safe static HTML)
-- ============================================================
INSERT IGNORE INTO `ptl_panel_info`
(`PANEL_ID`, `PANEL_NAME`, `PARENT_PANEL_ID`, `DIS_ORDER`, `CONTENT`, `PANEL_TYPE`, `PANEL_CLASSIFY`,
 `CREATE_USER`, `CREATE_DEPT`, `CREATE_TIME`, `UPDATE_USER`, `UPDATE_TIME`, `PORT_TYPE`, `CONTENT_TYPE`,
 `IS_DEFAULT`, `RELATE_ID`)
VALUES
('DEMO_PANEL_001', '演示组合绩效报告面板', NULL, 1, '<div class="report-panel"><h3>演示组合绩效报告面板</h3><p>组合 DEMO_PTL_001 绩效归因与胜率分析概览</p></div>', '01', '02', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '1', '02', 1, 'DEMO_HIS_001'),
('DEMO_PANEL_002', '演示同业对比报告面板', NULL, 2, '<div class="report-panel"><h3>演示同业对比报告面板</h3><p>组合 DEMO_PTL_002 同业竞争组排名对比概览</p></div>', '03', '02', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '2', '02', 0, 'DEMO_HIS_002');

-- ============================================================
-- 5. ptl_report_his_info: 2 historical report snapshots (composite PK)
-- ============================================================
INSERT IGNORE INTO `ptl_report_his_info`
(`REPORT_ID`, `PANEL_ID`, `REPORT_NAME`, `CONTENT`, `CREATE_USER`, `CREATE_TIME`,
 `UPDATE_USER`, `UPDATE_TIME`, `CREATE_DEPT`, `REMARK`)
VALUES
('DEMO_HIS_001', 'DEMO_PANEL_001', '2026年度组合绩效报告快照', '<div class="report-snapshot"><h3>2026年度组合绩效报告快照</h3><p>近1月收益率 1.25%，夏普比率 1.15，胜率 63%。</p></div>', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 'ROOT', '演示历史快照一'),
('DEMO_HIS_002', 'DEMO_PANEL_002', '2026年12月同业对比快照', '<div class="report-snapshot"><h3>2026年12月同业对比快照</h3><p>同业组 GRP_DEMO_001 综合排名第 1，综合得分 88.50。</p></div>', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 'ROOT', '演示历史快照二');

-- ============================================================
-- 6. ptl_card_info / ptl_card_comment_info: card and comment samples
-- ============================================================
INSERT IGNORE INTO `ptl_card_info`
(`CARD_ID`, `CARD_NAME`, `CARD_TYPE_1`, `CARD_TYPE_2`, `URL`, `THUMBNAIL_URL`, `WIDTH`, `HEIGHT`,
 `CREATE_USER`, `CREATE_TIME`, `UPDATE_USER`, `UPDATE_TIME`, `FILTER_DISPLAY_FIELD`, `FILTER_FIELD_TYPE`,
 `CARD_TIPS`, `CREATE_DEPT`, `CAN_SET_DISPLAY_FIELD`, `CARD_DISPLAY_TYPE`)
VALUES
('DEMO_CARD_001', '演示净值走势卡片', 'CHART', 'LINE', '/performance/winrate', NULL, 2, 1, 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 0, 'PERIOD', '演示净值与回撤走势卡片', 'ROOT', 'N', 'CARD'),
('DEMO_CARD_002', '演示胜率指标卡片', 'TABLE', 'METRIC', '/performance/winrate', NULL, 1, 1, 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 1, 'PERIOD', '演示胜率指标表格卡片', 'ROOT', 'Y', 'CARD');

INSERT IGNORE INTO `ptl_card_comment_info`
(`SEQ_NO`, `REPORT_ID`, `CARD_ID`, `CARD_PROP`, `COMMENT`, `CREATE_USER`, `CREATE_TIME`,
 `UPDATE_USER`, `UPDATE_TIME`, `CREATE_DEPT`, `REMARK`)
VALUES
('DEMO_CMT_001', 'DEMO_HIS_001', 'DEMO_CARD_001', 'demo-panel-001-card-001', '演示评论：近1月净值走势平稳，回撤可控。', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 'ROOT', '演示评论一'),
('DEMO_CMT_002', 'DEMO_HIS_001', 'DEMO_CARD_002', 'demo-panel-001-card-002', '演示评论：胜率指标表现良好，建议持续跟踪。', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 'ROOT', '演示评论二');

-- ============================================================
-- 7. tm_custom_template / tm_chart_panel_collect: template and collection samples
-- ============================================================
INSERT IGNORE INTO `tm_custom_template`
(`ID`, `TEMPLATE_NAME`, `TEMPLATE_TYPE`, `TEMPLATE_PURPOSE`, `TEMPLATE_STR`, `VERSION`,
 `TM_CREATER`, `TM_CREATETIME`, `TM_UPDATER`, `TM_UPDATETIME`)
VALUES
('DEMO_TPL_001', '演示季报模板', 'REPORT', 'QUARTERLY', '<div class="report-template"><h3>季度组合绩效报告模板</h3><p>请填写本期绩效结论。</p></div>', 1, 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('DEMO_TPL_002', '演示月报模板', 'REPORT', 'MONTHLY', '<div class="report-template"><h3>月度组合绩效报告模板</h3><p>请填写本月归因结论。</p></div>', 1, 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00');

INSERT IGNORE INTO `tm_chart_panel_collect`
(`ID`, `PANEL_ID`, `COLLECT_ORDER`, `IS_DEFAULT`, `TM_CREATETIME`, `TM_CREATER`, `TM_ORGID`,
 `TM_UPDATETIME`, `TM_UPDATER`, `TM_EFFECTFLAG`, `TM_FIELD1`, `TM_FIELD2`, `TM_FIELD3`)
VALUES
('DEMO_COLLECT_001', 'DEMO_PANEL_001', 1, 'Y', '2026-12-30 09:00:00', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '1', NULL, NULL, NULL),
('DEMO_COLLECT_002', 'DEMO_PANEL_002', 2, 'N', '2026-12-30 09:00:00', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '1', NULL, NULL, NULL);
