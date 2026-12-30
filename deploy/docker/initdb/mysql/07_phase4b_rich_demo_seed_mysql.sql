-- Phase 4B Task 2: rich synthetic demo seed for MySQL sandbox.
-- Business date is aligned with sys_date / jxu_sys_date: 2026-12-30.
-- All statements use INSERT IGNORE with fixed primary keys and never overwrite
-- Phase 1 ~ 4A seed rows or reconciliation fixtures. All data is synthetic.
SET NAMES utf8mb4;
USE cebrisk;

-- ============================================================
-- 1. Monitoring indicators & threshold parameters (10 new indicators)
-- ============================================================
INSERT IGNORE INTO `li_isup_indicator`
(`IND_ID`, `IND_NAME`, `IND_TYPE`, `EXPR`, `SUP_TYPE`, `TIME_POINT`, `SUP_FREQUENCY`, `SUP_DIRECTION`,
 `WARN_COND`, `APPROVE_COND`, `FOUL_COND`, `IS_ADJUST`, `ADJUST`, `IS_ENABLED`, `MEMO`,
 `CREATE_USER`, `CREATE_DEPT`, `CREATE_TIME`, `UPDATE_USER`, `UPDATE_TIME`, `IS_EXCP_WHEN_DIV_ZERO`,
 `COMPARE_DAYS`, `IS_DISPLAY_ORIGINAL`, `STATUS`, `li_ind_label`, `INDEX_STYLE_CLASSIFY`, `RISK_CATE`,
 `METRIC_PROP`, `METRIC_FREQ`, `LEAD_MANAGE`, `RESPONSIBLE_DEPART`, `REGULATORY_REQUIRE`, `DECIMAL_METHOD`, `IND_NUMBER`)
VALUES
('IND_P4B_001', '演示组合杠杆率监控', 'MARKET', 'SELECT LEVER_RATIO FROM tag_ptl_risk_daily', 'INTERNAL', '日终', '日终', '不超限', '>1.20', '>1.40', '>1.60', '否', 0, '是', '组合杠杆率演示监控指标', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '否', 1, '是', 'E', '演示标签P4B-1', '杠杆', '市场风险', '内控指标', '日终', '风险管理部', '资产管理部', '演示监管要求', '四舍五入', 'P4B-IND-001'),
('IND_P4B_002', '演示组合久期偏离度', 'MARKET', 'SELECT AVG_REMAIN_DURAION FROM tag_ptl_liquidity_risk', 'INTERNAL', '日终', '日终', '不超限', '>3.00', '>3.50', '>4.00', '否', 0, '是', '组合久期偏离演示监控指标', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '否', 1, '是', 'E', '演示标签P4B-2', '久期', '市场风险', '内控指标', '日终', '风险管理部', '资产管理部', '演示内控要求', '四舍五入', 'P4B-IND-002'),
('IND_P4B_003', '演示单券集中度', 'CONCENTRATION', 'SELECT SUM(FULL_MV)/SUM(TOTAL_ASSET) FROM dwd_val_detail', 'SUPERVISION', '日终', '日终', '不超限', '>10', '>12', '>15', '否', 0, '是', '单一证券集中度演示指标', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '否', 1, '是', 'E', '演示标签P4B-3', '集中度', '集中度风险', '监管指标', '日终', '风险管理部', '资产管理部', '演示监管要求', '四舍五入', 'P4B-IND-003'),
('IND_P4B_004', '演示信用债AA+以下占比', 'CREDIT', 'SELECT BOND_PERCENT FROM tag_ptl_fin_daily', 'INTERNAL', '日终', '日终', '不超限', '>15', '>20', '>25', '否', 0, '是', '低评级信用债占比演示指标', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '否', 1, '是', 'E', '演示标签P4B-4', '信用', '信用风险', '内控指标', '日终', '风险管理部', '资产管理部', '演示内控要求', '四舍五入', 'P4B-IND-004'),
('IND_P4B_005', '演示高流动性资产占比', 'LIQUIDITY', 'SELECT CASH_TCPBOND_RATIO FROM tag_ptl_liquidity_risk', 'SUPERVISION', '日终', '日终', '不低于下限', '<15', '<10', '<5', '否', 0, '是', '高流动性资产占比演示指标', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '否', 1, '是', 'E', '演示标签P4B-5', '流动性', '流动性风险', '监管指标', '日终', '风险管理部', '资产管理部', '演示监管要求', '四舍五入', 'P4B-IND-005'),
('IND_P4B_006', '演示7日可变现资产覆盖', 'LIQUIDITY', 'SELECT ASSET_RATIO_7D FROM tag_ptl_liquidity_risk', 'INTERNAL', '日终', '日终', '不低于下限', '<20', '<15', '<10', '否', 0, '是', '7日可变现资产覆盖率演示指标', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '否', 1, '是', 'E', '演示标签P4B-6', '流动性', '流动性风险', '内控指标', '日终', '风险管理部', '资产管理部', '演示内控要求', '四舍五入', 'P4B-IND-006'),
('IND_P4B_007', '演示年化波动率', 'MARKET', 'SELECT STD_1Y FROM tag_ptl_risk_daily', 'INTERNAL', '日终', '日终', '不超限', '>0.06', '>0.08', '>0.10', '否', 0, '是', '组合年化波动率演示指标', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '否', 1, '是', 'E', '演示标签P4B-7', '市场', '市场风险', '内控指标', '日终', '风险管理部', '资产管理部', '演示内控要求', '四舍五入', 'P4B-IND-007'),
('IND_P4B_008', '演示单日回撤线', 'MARKET', 'SELECT MAX_DRAWDOWN_1Y FROM tag_ptl_risk_daily', 'SUPERVISION', '日终', '日终', '不超限', '>0.05', '>0.08', '>0.10', '否', 0, '是', '组合回撤线演示监控指标', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '否', 1, '是', 'E', '演示标签P4B-8', '回撤', '市场风险', '监管指标', '日终', '风险管理部', '资产管理部', '演示监管要求', '四舍五入', 'P4B-IND-008'),
('IND_P4B_009', '演示非标资产占比', 'CONCENTRATION', 'SELECT NONSTAND_PERCENT FROM tag_ptl_fin_daily', 'INTERNAL', '日终', '日终', '不超限', '>20', '>25', '>30', '否', 0, '是', '非标资产占比演示指标', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '否', 1, '是', 'E', '演示标签P4B-9', '集中度', '集中度风险', '内控指标', '日终', '风险管理部', '资产管理部', '演示内控要求', '四舍五入', 'P4B-IND-009'),
('IND_P4B_010', '演示前十大投资者集中度', 'CONCENTRATION', 'SELECT INVESTER_RATIO_TOP10 FROM tag_ptl_liquidity_risk', 'SUPERVISION', '日终', '日终', '不超限', '>60', '>70', '>80', '否', 0, '是', '前十大投资者集中度演示指标', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '否', 1, '是', 'E', '演示标签P4B-10', '集中度', '集中度风险', '监管指标', '日终', '风险管理部', '资产管理部', '演示监管要求', '四舍五入', 'P4B-IND-010');

INSERT IGNORE INTO `li_isup_indicator_para`
(`PARA_CODE`, `PARA_NAME`, `IS_FORBID`, `FORBID_ENUM`, `CREATE_USER`, `CREATE_DEPT`, `CREATE_TIME`,
 `UPDATE_USER`, `UPDATE_TIME`, `MODEL_CODE`, `MODEL_VALUE`, `IS_UP_REDIS`, `PARAM_DATA_TYPE`)
VALUES
('PARA_P4B_001', '演示杠杆率阈值参数', '否', '["关注","禁投"]', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 'MODEL_P4B_A', '1.4', 'N', 'DECIMAL'),
('PARA_P4B_002', '演示久期阈值参数', '否', '["关注","禁投"]', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 'MODEL_P4B_B', '3.5', 'N', 'DECIMAL'),
('PARA_P4B_003', '演示集中度阈值参数', '是', '["预警","违规"]', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 'MODEL_P4B_C', '15', 'Y', 'DECIMAL'),
('PARA_P4B_004', '演示信用评级阈值参数', '否', '["关注","禁投"]', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 'MODEL_P4B_D', '20', 'N', 'DECIMAL'),
('PARA_P4B_005', '演示流动性下限参数', '是', '["预警","违规"]', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 'MODEL_P4B_E', '10', 'Y', 'DECIMAL'),
('PARA_P4B_006', '演示回撤阈值参数', '否', '["预警","审批"]', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 'MODEL_P4B_F', '8', 'N', 'STRING');

INSERT IGNORE INTO `li_isup_indicator_para_dtl`
(`PARA_CODE`, `PARA_GRANULARITY`, `PARA_DISPLAY_TYPE`, `CONTENT`, `REDIS_FIELD`, `IS_FRESH_CAN_TRD`,
 `CREATE_USER`, `CREATE_DEPT`, `CREATE_TIME`, `UPDATE_USER`, `UPDATE_TIME`)
VALUES
('PARA_P4B_001', '日终', 'SQL', 'SELECT 1.40', 'p4b:ind:001', '是', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('PARA_P4B_002', '日终', 'SQL', 'SELECT 3.50', 'p4b:ind:002', '是', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('PARA_P4B_003', '日终', 'FIX', '15', 'p4b:ind:003', '否', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('PARA_P4B_004', '实占', 'FIX', '20', 'p4b:ind:004', '否', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('PARA_P4B_005', '预占', 'FIX', '10', 'p4b:ind:005', '否', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('PARA_P4B_006', '日终', 'SQL', 'SELECT 8', 'p4b:ind:006', '是', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00');

INSERT IGNORE INTO `li_isup_fix_recode`
(`PARA_CODE`, `CONTENT`, `VALID_DATE`, `NOTIFY_DATE`, `CREATE_USER`, `CREATE_DEPT`, `CREATE_TIME`, `UPDATE_USER`, `UPDATE_TIME`)
VALUES
('PARA_P4B_001', '1.40', '2026-12-30 00:00:00', '2026-12-30 09:00:00', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('PARA_P4B_003', '15', '2026-12-30 00:00:00', '2026-12-30 09:00:00', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00'),
('PARA_P4B_005', '10', '2026-12-30 00:00:00', '2026-12-30 09:00:00', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00');

-- ============================================================
-- 2. 20 rich demo portfolios metadata associations:
--    indicator bindings + portfolio package membership
-- ============================================================
INSERT IGNORE INTO `li_portfolio_indicator`
(`PORTFOLIO_ID`, `IND_ID`, `PORTFOLIO_LEVEL`, `START_DATE`, `END_DATE`, `CREATE_USER`, `CREATE_DEPT`,
 `CREATE_TIME`, `UPDATE_USER`, `UPDATE_TIME`, `CAPITAL_SOURCE`, `INPUT_TYPE`)
VALUES
('P4B_PTL_001', 'IND_P4B_001', '单组合', '2026-10-28 00:00:00', NULL, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '自有资金', '手工'),
('P4B_PTL_002', 'IND_P4B_002', '单组合', '2026-10-28 00:00:00', NULL, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '理财资金', '手工'),
('P4B_PTL_003', 'IND_P4B_003', '单组合', '2026-10-28 00:00:00', NULL, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '自有资金', '手工'),
('P4B_PTL_004', 'IND_P4B_004', '单组合', '2026-10-28 00:00:00', NULL, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '委托资金', '手工'),
('P4B_PTL_005', 'IND_P4B_005', '单组合', '2026-10-28 00:00:00', NULL, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '理财资金', '手工'),
('P4B_PTL_006', 'IND_P4B_006', '单组合', '2026-10-28 00:00:00', NULL, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '自有资金', '手工'),
('P4B_PTL_007', 'IND_P4B_007', '单组合', '2026-10-28 00:00:00', NULL, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '委托资金', '手工'),
('P4B_PTL_008', 'IND_P4B_008', '单组合', '2026-10-28 00:00:00', NULL, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '理财资金', '手工'),
('P4B_PTL_009', 'IND_P4B_009', '单组合', '2026-10-28 00:00:00', NULL, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '自有资金', '手工'),
('P4B_PTL_010', 'IND_P4B_010', '单组合', '2026-10-28 00:00:00', NULL, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '委托资金', '手工'),
('P4B_PTL_011', 'IND_P4B_001', '单组合', '2026-10-28 00:00:00', NULL, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '理财资金', '手工'),
('P4B_PTL_012', 'IND_P4B_002', '单组合', '2026-10-28 00:00:00', NULL, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '自有资金', '手工'),
('P4B_PTL_013', 'IND_P4B_003', '单组合', '2026-10-28 00:00:00', NULL, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '委托资金', '手工'),
('P4B_PTL_014', 'IND_P4B_004', '单组合', '2026-10-28 00:00:00', NULL, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '理财资金', '手工'),
('P4B_PTL_015', 'IND_P4B_005', '单组合', '2026-10-28 00:00:00', NULL, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '自有资金', '手工'),
('P4B_PTL_016', 'IND_P4B_006', '单组合', '2026-10-28 00:00:00', NULL, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '委托资金', '手工'),
('P4B_PTL_017', 'IND_P4B_007', '单组合', '2026-10-28 00:00:00', NULL, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '理财资金', '手工'),
('P4B_PTL_018', 'IND_P4B_008', '单组合', '2026-10-28 00:00:00', NULL, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '自有资金', '手工'),
('P4B_PTL_019', 'IND_P4B_009', '单组合', '2026-10-28 00:00:00', NULL, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '委托资金', '手工'),
('P4B_PTL_020', 'IND_P4B_010', '单组合', '2026-10-28 00:00:00', NULL, 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '理财资金', '手工');

INSERT IGNORE INTO `li_portfolio_package`
(`PTL_BAG_ID`, `PTL_BAG_NAME`, `CREATE_USER`, `CREATE_DEPT`, `CREATE_TIME`, `UPDATE_USER`, `UPDATE_TIME`)
VALUES
('P4B_BAG_001', 'Phase 4B 演示组合包', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00');

INSERT IGNORE INTO `li_portfolio_package_dtl`
(`PTL_BAG_ID`, `PORTFOLIO_ID`, `CREATE_USER`, `CREATE_DEPT`, `CREATE_TIME`, `UPDATE_USER`, `UPDATE_TIME`, `INPUT_TYPE`)
VALUES
('P4B_BAG_001', 'P4B_PTL_001', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '手工'),
('P4B_BAG_001', 'P4B_PTL_002', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '手工'),
('P4B_BAG_001', 'P4B_PTL_003', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '手工'),
('P4B_BAG_001', 'P4B_PTL_004', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '手工'),
('P4B_BAG_001', 'P4B_PTL_005', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '手工'),
('P4B_BAG_001', 'P4B_PTL_006', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '手工'),
('P4B_BAG_001', 'P4B_PTL_007', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '手工'),
('P4B_BAG_001', 'P4B_PTL_008', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '手工'),
('P4B_BAG_001', 'P4B_PTL_009', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '手工'),
('P4B_BAG_001', 'P4B_PTL_010', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '手工'),
('P4B_BAG_001', 'P4B_PTL_011', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '手工'),
('P4B_BAG_001', 'P4B_PTL_012', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '手工'),
('P4B_BAG_001', 'P4B_PTL_013', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '手工'),
('P4B_BAG_001', 'P4B_PTL_014', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '手工'),
('P4B_BAG_001', 'P4B_PTL_015', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '手工'),
('P4B_BAG_001', 'P4B_PTL_016', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '手工'),
('P4B_BAG_001', 'P4B_PTL_017', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '手工'),
('P4B_BAG_001', 'P4B_PTL_018', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '手工'),
('P4B_BAG_001', 'P4B_PTL_019', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '手工'),
('P4B_BAG_001', 'P4B_PTL_020', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '手工');

INSERT IGNORE INTO `li_specific_asset_type`
(`SPECIFIC_ID`, `BRANCH`, `TYPE_1`, `TYPE_2`, `TYPE_3`, `TYPE_4`, `FINPROD_ID`, `IS_BADASSET`,
 `IS_UNLISTEDEQUITY`, `IS_REGULATION`, `CREATE_USER`, `CREATE_DEPT`, `CREATE_TIME`, `UPDATE_USER`, `UPDATE_TIME`,
 `IS_CREDIT_ASSET`, `IS_FLOW_LIMITED`, `IS_EARLY_WITHDRAWALS`)
VALUES
('SPEC_P4B_001', 1, '固定收益', '利率债', '国债', '标准资产', 'P4B_AST_001', '否', '否', '否', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '否', '否', 'N'),
('SPEC_P4B_002', 1, '固定收益', '信用债', '公司债', '标准资产', 'P4B_AST_002', '否', '否', '否', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '是', '否', 'N'),
('SPEC_P4B_003', 1, '权益', '股票', '主板', '标准资产', 'P4B_AST_003', '否', '否', '否', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '否', '是', 'N'),
('SPEC_P4B_004', 2, '固定收益', '基金', '债券基金', '标准资产', 'P4B_AST_004', '否', '否', '否', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '否', '否', 'Y');

-- ============================================================
-- 3. Rectification records / details, reminders and monitoring logs
-- ============================================================
INSERT IGNORE INTO `li_isup_rectify`
(`SEQ_NO`, `RECTIFY_ID`, `RECTIFY_NAME`, `CREATE_USER`, `CREATE_TIME`, `UPDATE_USER`, `UPDATE_TIME`, `INPUT_TYPE`)
VALUES
('RECT_P4B_001', 'RID_P4B_001', '4B演示整改单-杠杆率超限', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '手工'),
('RECT_P4B_002', 'RID_P4B_002', '4B演示整改单-久期偏离', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '手工'),
('RECT_P4B_003', 'RID_P4B_003', '4B演示整改单-集中度压降', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '手工'),
('RECT_P4B_004', 'RID_P4B_004', '4B演示整改单-流动性补充', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '手工'),
('RECT_P4B_005', 'RID_P4B_005', '4B演示整改单-信用评级优化', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '手工');

INSERT IGNORE INTO `li_isup_rectify_det`
(`SEQ_NO`, `SN`, `RECTIFY_ID`, `issue_type`, `issue_source`, `ISSUE_TEXT`, `RECTIFY_PLAN`, `RECTIFY_START_DATE`,
 `RECTIFY_END_DATE`, `RECTIFY_PLAN_IMPL`, `IS_RECTIFY`, `RECTIFY_CONTACT`, `PROOF_MATERIAL`, `evaluate_sec`,
 `IS_RECOGNIZED`, `SUPERVISION_OPTION`, `CREATE_USER`, `CREATE_TIME`, `UPDATE_USER`, `UPDATE_TIME`, `INPUT_TYPE`)
VALUES
('RECT_P4B_DET_001', '1', 'RID_P4B_001', '市场', '系统监测', 'P4B_PTL_003 杠杆率超过预警线', '压降回购规模并补充资本', '2026-12-30', '2027-01-20', '已制定压降计划', '否', '演示联系人P4B甲', '演示材料P4B-1', '演示评估部门', '否', '持续跟踪', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '手工'),
('RECT_P4B_DET_002', '2', 'RID_P4B_001', '市场', '系统监测', 'P4B_PTL_011 杠杆率接近违规线', '动态调整杠杆敞口', '2026-12-30', '2027-01-15', '已启动敞口调整', '否', '演示联系人P4B乙', '演示材料P4B-2', '演示评估部门', '否', '持续跟踪', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '手工'),
('RECT_P4B_DET_003', '1', 'RID_P4B_002', '市场', '系统监测', 'P4B_PTL_002 组合久期偏离基准', '缩短组合久期至目标区间', '2026-12-30', '2027-01-25', '已调整利率债持仓', '是', '演示联系人P4B丙', '演示材料P4B-3', '演示评估部门', '是', '确认整改完成', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '手工'),
('RECT_P4B_DET_004', '1', 'RID_P4B_003', '集中度', '系统监测', 'P4B_PTL_007 单一资产集中度超限', '分散单一证券投资比例', '2026-12-30', '2027-01-30', '已完成分散化交易', '是', '演示联系人P4B丁', '演示材料P4B-4', '演示评估部门', '是', '确认整改完成', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '手工'),
('RECT_P4B_DET_005', '2', 'RID_P4B_003', '集中度', '系统监测', 'P4B_PTL_013 前十大投资者集中度偏高', '引入新增机构投资者', '2026-12-30', '2027-02-05', '已开展渠道拓展', '否', '演示联系人P4B戊', '演示材料P4B-5', '演示评估部门', '否', '持续跟踪', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '手工'),
('RECT_P4B_DET_006', '1', 'RID_P4B_004', '流动性', '系统监测', 'P4B_PTL_005 高流动性资产占比偏低', '增配利率债与货币基金', '2026-12-30', '2027-01-18', '已提交增配方案', '否', '演示联系人P4B己', '演示材料P4B-6', '演示评估部门', '否', '按计划推进', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '手工'),
('RECT_P4B_DET_007', '2', 'RID_P4B_004', '流动性', '系统监测', 'P4B_PTL_015 7日可变现资产覆盖率不足', '优化资产到期结构', '2026-12-30', '2027-01-28', '已制定调整计划', '否', '演示联系人P4B庚', '演示材料P4B-7', '演示评估部门', '否', '持续跟踪', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '手工'),
('RECT_P4B_DET_008', '1', 'RID_P4B_005', '信用', '系统监测', 'P4B_PTL_004 低评级信用债占比超过预警线', '优化信用债评级结构', '2026-12-30', '2027-02-10', '已完成信用债置换', '是', '演示联系人P4B辛', '演示材料P4B-8', '演示评估部门', '是', '确认整改完成', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '手工');

INSERT IGNORE INTO `remind_event_list`
(`PRIMARY_KEY_ID`, `ID`, `REMIND_EVENT`, `REMIND_USER`, `REMIND_DEPT`, `EVENT_STATUS`, `CREATE_USER`, `CREATE_DEPT`, `CREATE_TIME`, `UPDATE_USER`, `UPDATE_TIME`, `INPUT_TYPE`)
VALUES
(9101, 'REMIND_P4B_001', '4B演示待办-杠杆率整改', 'demo', 'ORG_DEMO', '待处理', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '手工'),
(9102, 'REMIND_P4B_002', '4B演示待办-久期偏离整改', 'demo', 'ORG_DEMO', '处理中', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '手工'),
(9103, 'REMIND_P4B_003', '4B演示待办-集中度压降', 'padmin', 'ROOT', '待处理', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '手工'),
(9104, 'REMIND_P4B_004', '4B演示待办-流动性补充', 'demo', 'ORG_DEMO', '已完成', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '手工'),
(9105, 'REMIND_P4B_005', '4B演示待办-信用评级优化', 'padmin', 'ROOT', '处理中', 'padmin', 'ROOT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '手工');

INSERT IGNORE INTO `li_isup_log`
(`LOG_ID`, `FUNCTION_ID`, `PORTFOLIO_ID`, `IND_ID`, `LOG_LVL`, `MESSAGE`, `LOG_TIME`,
 `CREATE_USER`, `CREATE_DEPT`, `CREATE_TIME`, `UPDATE_USER`, `UPDATE_TIME`)
VALUES
('LOG_P4B_001', 'MONITOR_RUN', 'P4B_PTL_001', 'IND_P4B_001', 'INFO', '4B演示组合监控执行完成-正常', '2026-12-30 09:20:00', 'padmin', 'ROOT', '2026-12-30 09:20:00', 'padmin', '2026-12-30 09:20:00'),
('LOG_P4B_002', 'MONITOR_RUN', 'P4B_PTL_002', 'IND_P4B_002', 'WARN', '4B演示组合监控触发预警-久期偏离', '2026-12-30 09:21:00', 'padmin', 'ROOT', '2026-12-30 09:21:00', 'padmin', '2026-12-30 09:21:00'),
('LOG_P4B_003', 'MONITOR_RUN', 'P4B_PTL_003', 'IND_P4B_003', 'ERROR', '4B演示组合监控触发违规-集中度超限', '2026-12-30 09:22:00', 'padmin', 'ROOT', '2026-12-30 09:22:00', 'padmin', '2026-12-30 09:22:00'),
('LOG_P4B_004', 'MONITOR_RUN', 'P4B_PTL_004', 'IND_P4B_004', 'WARN', '4B演示组合监控触发预警-信用评级', '2026-12-30 09:23:00', 'padmin', 'ROOT', '2026-12-30 09:23:00', 'padmin', '2026-12-30 09:23:00'),
('LOG_P4B_005', 'MONITOR_RUN', 'P4B_PTL_005', 'IND_P4B_005', 'WARN', '4B演示组合监控触发预警-流动性不足', '2026-12-30 09:24:00', 'padmin', 'ROOT', '2026-12-30 09:24:00', 'padmin', '2026-12-30 09:24:00'),
('LOG_P4B_006', 'MONITOR_RUN', 'P4B_PTL_006', 'IND_P4B_006', 'INFO', '4B演示组合监控执行完成-正常', '2026-12-30 09:25:00', 'padmin', 'ROOT', '2026-12-30 09:25:00', 'padmin', '2026-12-30 09:25:00'),
('LOG_P4B_007', 'MONITOR_RUN', 'P4B_PTL_007', 'IND_P4B_007', 'WARN', '4B演示组合监控触发预警-波动率', '2026-12-30 09:26:00', 'padmin', 'ROOT', '2026-12-30 09:26:00', 'padmin', '2026-12-30 09:26:00'),
('LOG_P4B_008', 'MONITOR_RUN', 'P4B_PTL_008', 'IND_P4B_008', 'INFO', '4B演示组合监控执行完成-正常', '2026-12-30 09:27:00', 'padmin', 'ROOT', '2026-12-30 09:27:00', 'padmin', '2026-12-30 09:27:00'),
('LOG_P4B_009', 'MONITOR_RUN', 'P4B_PTL_009', 'IND_P4B_009', 'WARN', '4B演示组合监控触发预警-非标占比', '2026-12-30 09:28:00', 'padmin', 'ROOT', '2026-12-30 09:28:00', 'padmin', '2026-12-30 09:28:00'),
('LOG_P4B_010', 'MONITOR_RUN', 'P4B_PTL_010', 'IND_P4B_010', 'ERROR', '4B演示组合监控触发违规-投资者集中度', '2026-12-30 09:29:00', 'padmin', 'ROOT', '2026-12-30 09:29:00', 'padmin', '2026-12-30 09:29:00'),
('LOG_P4B_011', 'RECTIFY', 'P4B_PTL_003', 'IND_P4B_003', 'INFO', '4B演示整改单创建并进入跟踪', '2026-12-30 09:30:00', 'padmin', 'ROOT', '2026-12-30 09:30:00', 'padmin', '2026-12-30 09:30:00'),
('LOG_P4B_012', 'RECTIFY', 'P4B_PTL_007', 'IND_P4B_003', 'INFO', '4B演示整改单已完成并复核', '2026-12-30 09:31:00', 'padmin', 'ROOT', '2026-12-30 09:31:00', 'padmin', '2026-12-30 09:31:00');

-- ============================================================
-- 4. Rich stress-test scenarios, templates, liquidity coefficients and history tasks
-- ============================================================
INSERT IGNORE INTO `st_scenario`
(`id`, `scenario_code`, `scenario_name`, `scenario_type`, `shock_params_json`, `status`,
 `created_by`, `created_at`, `updated_by`, `updated_at`, `deleted`)
VALUES
(104, 'ST_SCENE_RATE_100BP', '利率+100bp', 'RATE', '{"rateShiftBp": 100}', 'ACTIVE', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 0),
(105, 'ST_SCENE_CREDIT_150BP', '信用利差+150bp', 'CREDIT_SPREAD', '{"creditSpreadBp": 150}', 'ACTIVE', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 0),
(106, 'ST_SCENE_LIQ_HEAVY', '流动性重度赎回', 'LIQUIDITY', '{"redemptionRatePct": 35}', 'ACTIVE', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 0),
(107, 'ST_SCENE_COMBO_STRESS', '利率与信用组合冲击', 'COMBINED', '{"rateShiftBp": 75, "creditSpreadBp": 100}', 'ACTIVE', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 0),
(108, 'ST_SCENE_EQUITY_DROP', '权益市场下跌20%', 'EQUITY', '{"equityDropPct": 20}', 'ACTIVE', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 0);

INSERT IGNORE INTO `st_template`
(`id`, `template_code`, `template_name`, `scenario_ids_json`, `output_indicators_json`,
 `port_ids_json`, `is_default`, `created_by`, `created_at`, `updated_by`, `updated_at`, `deleted`)
VALUES
(203, 'ST_TPL_RATE_100', '利率+100bp压测模板', '[104]', '["NET_VALUE_FALL_AMT","NET_VALUE_FALL_RATE","FLOW_COMP_IND"]', '["P4B_PTL_001","P4B_PTL_002","P4B_PTL_003"]', 0, 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 0),
(204, 'ST_TPL_CREDIT_150', '信用利差+150bp压测模板', '[105]', '["NET_VALUE_FALL_AMT","NET_VALUE_FALL_RATE"]', '["P4B_PTL_004","P4B_PTL_005","P4B_PTL_006"]', 0, 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 0),
(205, 'ST_TPL_COMBO', '组合冲击压测模板', '[107,104,105]', '["NET_VALUE_FALL_AMT","NET_VALUE_FALL_RATE","FLOW_COMP_IND"]', '["P4B_PTL_001","P4B_PTL_002","P4B_PTL_003","P4B_PTL_004","P4B_PTL_005"]', 0, 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 0),
(206, 'ST_TPL_LIQ_HEAVY', '流动性重度赎回压测模板', '[106]', '["FLOW_COMP_IND","NET_VALUE_FALL_RATE"]', '["P4B_PTL_001","P4B_PTL_002"]', 0, 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 0),
(208, 'ST_TPL_EQUITY', '权益市场下跌压测模板', '[108]', '["NET_VALUE_FALL_RATE"]', '["P4B_PTL_010","P4B_PTL_011"]', 0, 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 0);

INSERT IGNORE INTO `st_liquidity_coeff`
(`id`, `asset_class`, `term_bucket`, `conversion_coeff`, `redemption_shock_rate`, `effective_date`,
 `created_by`, `created_at`, `updated_by`, `updated_at`, `deleted`)
VALUES
(305, '利率债', '3-5Y', 0.920000, 0.120000, '2026-12-30', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 0),
(306, '信用债', '1Y以内', 0.940000, 0.080000, '2026-12-30', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 0),
(307, '信用债', '3-5Y', 0.860000, 0.180000, '2026-12-30', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 0),
(308, '非标资产', '不限', 0.650000, 0.250000, '2026-12-30', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 0);

INSERT IGNORE INTO `st_task_run`
(`id`, `task_id`, `template_snapshot_json`, `scenario_snapshot_json`, `biz_date`,
 `port_ids_json`, `engine_type`, `status`, `progress`, `error_message`, `duration_ms`,
 `created_by`, `created_at`, `updated_by`, `updated_at`, `deleted`)
VALUES
(5001, 'ST_DEMO_HIST_002',
 '{"id":203,"templateCode":"ST_TPL_RATE_100","templateName":"利率+100bp压测模板","scenarioIds":[104],"outputIndicators":["NET_VALUE_FALL_AMT","NET_VALUE_FALL_RATE","FLOW_COMP_IND"],"portIds":["P4B_PTL_001","P4B_PTL_002","P4B_PTL_003"]}',
 '{"id":104,"scenarioCode":"ST_SCENE_RATE_100BP","scenarioName":"利率+100bp","scenarioType":"RATE","shockParams":{"rateShiftBp":100}}',
 '2026-12-30', '["P4B_PTL_001","P4B_PTL_002","P4B_PTL_003"]', 'local-deterministic', 'SUCCEEDED', 100, NULL, 156,
 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 0),
(5002, 'ST_DEMO_HIST_003',
 '{"id":204,"templateCode":"ST_TPL_CREDIT_150","templateName":"信用利差+150bp压测模板","scenarioIds":[105],"outputIndicators":["NET_VALUE_FALL_AMT","NET_VALUE_FALL_RATE"],"portIds":["P4B_PTL_004","P4B_PTL_005","P4B_PTL_006"]}',
 '{"id":105,"scenarioCode":"ST_SCENE_CREDIT_150BP","scenarioName":"信用利差+150bp","scenarioType":"CREDIT_SPREAD","shockParams":{"creditSpreadBp":150}}',
 '2026-12-30', '["P4B_PTL_004","P4B_PTL_005","P4B_PTL_006"]', 'local-deterministic', 'SUCCEEDED', 100, NULL, 173,
 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 0),
(5003, 'ST_DEMO_RICH_001',
 '{"id":205,"templateCode":"ST_TPL_COMBO","templateName":"组合冲击压测模板","scenarioIds":[107,104,105],"outputIndicators":["NET_VALUE_FALL_AMT","NET_VALUE_FALL_RATE","FLOW_COMP_IND"],"portIds":["P4B_PTL_001","P4B_PTL_002","P4B_PTL_003","P4B_PTL_004","P4B_PTL_005"]}',
 '{"id":107,"scenarioCode":"ST_SCENE_COMBO_STRESS","scenarioName":"利率与信用组合冲击","scenarioType":"COMBINED","shockParams":{"rateShiftBp":75,"creditSpreadBp":100}}',
 '2026-12-30', '["P4B_PTL_001","P4B_PTL_002","P4B_PTL_003","P4B_PTL_004","P4B_PTL_005"]', 'local-deterministic', 'SUCCEEDED', 100, NULL, 214,
 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 0),
(5004, 'ST_DEMO_HIST_004',
 '{"id":206,"templateCode":"ST_TPL_LIQ_HEAVY","templateName":"流动性重度赎回压测模板","scenarioIds":[106],"outputIndicators":["FLOW_COMP_IND","NET_VALUE_FALL_RATE"],"portIds":["P4B_PTL_001","P4B_PTL_002"]}',
 '{"id":106,"scenarioCode":"ST_SCENE_LIQ_HEAVY","scenarioName":"流动性重度赎回","scenarioType":"LIQUIDITY","shockParams":{"redemptionRatePct":35}}',
 '2026-12-30', '["P4B_PTL_001","P4B_PTL_002"]', 'local-deterministic', 'FAILED', 80, '演示失败任务：输入组合估值快照缺失', 88,
 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 0),
(5005, 'ST_DEMO_HIST_005',
 '{"id":205,"templateCode":"ST_TPL_COMBO","templateName":"组合冲击压测模板","scenarioIds":[107],"outputIndicators":["NET_VALUE_FALL_AMT"],"portIds":["P4B_PTL_008","P4B_PTL_009"]}',
 '{"id":107,"scenarioCode":"ST_SCENE_COMBO_STRESS","scenarioName":"利率与信用组合冲击","scenarioType":"COMBINED","shockParams":{"rateShiftBp":75,"creditSpreadBp":100}}',
 '2026-12-30', '["P4B_PTL_008","P4B_PTL_009"]', 'local-deterministic', 'CANCELLED', 40, '演示取消任务：人工中止', 32,
 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 0),
(5006, 'ST_DEMO_HIST_006',
 '{"id":208,"templateCode":"ST_TPL_EQUITY","templateName":"权益市场下跌压测模板","scenarioIds":[108],"outputIndicators":["NET_VALUE_FALL_RATE"],"portIds":["P4B_PTL_010","P4B_PTL_011"]}',
 '{"id":108,"scenarioCode":"ST_SCENE_EQUITY_DROP","scenarioName":"权益市场下跌20%","scenarioType":"EQUITY","shockParams":{"equityDropPct":20}}',
 '2026-12-30', '["P4B_PTL_010","P4B_PTL_011"]', 'local-deterministic', 'RUNNING', 45, NULL, NULL,
 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 0);
