-- Phase 3B_A Task 2: synthetic demo seed for ClickHouse sandbox.
-- Business date is aligned with MySQL sys_date / jxu_sys_date: 2026-12-30.
-- All CollapsingMergeTree inserts set _sign = 1 explicitly.

-- ============================================================
-- 1. dwd_ptl_info: 5 demo portfolios (covers Array(String) and non-null columns)
-- ============================================================
INSERT INTO chdb.dwd_ptl_info
(PORT_ID, PORT_NAME, PORT_RE, CCY, INVEST_TYPE, PORT_TYPE, MANAGERS, RISK_LEVEL, VDATE, MDATE,
 START_DATE, END_DATE, AGENCY, SALEAREA, ASSIST_MANAGERS, INIT_NET_ASSET, CON_BENCHMARK,
 CON_BENCHMARK_UP, CON_BENCHMARK_DOWN, CONBENCHMARK_DOWN, PORT_SERIES, PARENT_PORT_ID,
 CALEDAR_TYPE, SPV_IN_RATEGY, BRAND_TYPE, PRODUCT_TYPE, PRODUCT_DETAIL_TYPE, PRODUCT_FORM,
 EVALUATE_PROVIDING_FREQUENCY, CASH_MANAGEMENT, WAREHOUSE_CONSTRUCTION, SINGLE_INVESTMENT,
 CREATE_USER, CREATE_TIME, UPDATE_USER, UPDATE_TIME, _sign)
VALUES
('DEMO_PTL_001', '演示稳健配置组合', '稳健一号', 'CNY', '固定收益', '单组合', '演示经理甲', 'R2', '2026-01-01', '2099-12-31',
 '2026-01-01', NULL, ['演示机构甲', '演示机构乙'], ['总行', '演示分公司'], ['演示助理甲'], 1200000000.0000, 'DEMO_BENCH_001',
 'DEMO_BENCH_UP', 'DEMO_BENCH_DOWN', 0.0000, 'SERIES_A', NULL,
 '实际天数', '自有', '标品', '资产管理计划', '固定收益类', '契约型',
 '日', '否', '否', '否', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 1),
('DEMO_PTL_002', '演示均衡配置组合', '均衡一号', 'CNY', '混合', '单组合', '演示经理乙', 'R3', '2026-01-01', '2099-12-31',
 '2026-01-01', NULL, ['演示机构甲'], ['总行'], ['演示助理乙'], 850000000.0000, 'DEMO_BENCH_002',
 'DEMO_BENCH_UP', 'DEMO_BENCH_DOWN', 0.0000, 'SERIES_A', NULL,
 '实际天数', '自有', '标品', '资产管理计划', '混合类', '契约型',
 '日', '否', '否', '否', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 1),
('DEMO_PTL_003', '演示成长权益组合', '成长一号', 'CNY', '权益', '单组合', '演示经理丙', 'R4', '2026-01-01', '2099-12-31',
 '2026-01-01', NULL, ['演示机构丙', '演示机构丁'], ['演示分公司'], ['演示助理丙'], 620000000.0000, 'DEMO_BENCH_003',
 'DEMO_BENCH_UP', 'DEMO_BENCH_DOWN', 0.0000, 'SERIES_B', NULL,
 '实际天数', '自有', '标品', '资产管理计划', '权益类', '契约型',
 '日', '否', '否', '否', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 1),
('DEMO_PTL_004', '演示现金管理组合', '现金一号', 'CNY', '现金类', '单组合', '演示经理丁', 'R1', '2026-01-01', '2099-12-31',
 '2026-01-01', NULL, ['演示机构甲'], ['总行'], ['演示助理丁'], 1500000000.0000, 'DEMO_BENCH_001',
 'DEMO_BENCH_UP', 'DEMO_BENCH_DOWN', 0.0000, 'SERIES_C', NULL,
 '实际天数', '自有', '标品', '资产管理计划', '现金管理类', '契约型',
 '日', '否', '否', '否', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 1),
('DEMO_PTL_005', '演示多资产组合', '多资产一号', 'CNY', '混合', '组合包', '演示经理戊', 'R3', '2026-01-01', '2099-12-31',
 '2026-01-01', NULL, ['演示机构乙', '演示机构丁'], ['总行', '演示分公司'], ['演示助理戊'], 980000000.0000, 'DEMO_BENCH_003',
 'DEMO_BENCH_UP', 'DEMO_BENCH_DOWN', 0.0000, 'SERIES_B', 'DEMO_PTL_002',
 '实际天数', '自有', '标品', '资产管理计划', '混合类', '契约型',
 '日', '否', '否', '否', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 1);

-- ============================================================
-- 2. dwd_ast_info: 8 demo assets
-- ============================================================
INSERT INTO chdb.dwd_ast_info
(SEC_ID, SEC_NAME, SEC_ABBR, SEC_TYPE, SEC_TYPE2, SEC_TYPE3, CCY, CUSTOMER_NAME, TRADE_MARKET,
 RISK_RATING, START_DATE, END_DATE, VDATE, MDATE, MARKET_ID, EXTERNAL_ID, DATASOURCE_TYPE,
 OPEN_TYPE, BOARD, OUPON_SPECIES, STOCT_INVEST_NATURE, CHENG_TOU_ELVEL, CHENG_TOU_FALG,
 COL_RATE, REPO_INITIAL_DATE, REPO_DUE_DATE, IS_MODIFY, G06_TYPE5, ASET_RISK_LVL_CODE,
 CREATE_USER, CREATE_TIME, UPDATE_USER, UPDATE_TIME, _sign)
VALUES
('DEMO_AST_001', '演示国债001', '国债001', 'BOND', '利率债', '国债', 'CNY', '演示发行人甲', '银行间', 'R1',
 '2026-01-01', '2099-12-31', '2026-01-01', '2031-01-01', 'MKT_DEMO', 'EXT_DEMO_001', 'DEMO',
 '开放', '主板', '固定利率', '不适用', '否', '否',
 0.0000, '2026-01-01', '2026-01-01', '否', '正常类', 'R1', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 1),
('DEMO_AST_002', '演示金融债002', '金融债002', 'BOND', '信用债', '金融债', 'CNY', '演示发行人乙', '银行间', 'R2',
 '2026-01-01', '2099-12-31', '2026-01-01', '2030-06-30', 'MKT_DEMO', 'EXT_DEMO_002', 'DEMO',
 '开放', '主板', '固定利率', '不适用', '否', '否',
 0.0000, '2026-01-01', '2026-01-01', '否', '正常类', 'R2', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 1),
('DEMO_AST_003', '演示股票003', '股票003', 'EQUITY', '境内股票', '主板', 'CNY', '演示发行人丙', '上交所', 'R3',
 '2026-01-01', '2099-12-31', '2026-01-01', '2099-12-31', 'MKT_DEMO', 'EXT_DEMO_003', 'DEMO',
 '开放', '主板', '不适用', '普通股', '否', '否',
 0.0000, '2026-01-01', '2026-01-01', '否', '关注类', 'R3', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 1),
('DEMO_AST_004', '演示基金004', '基金004', 'FUND', '公募基金', '货币型', 'CNY', '演示发行人丁', '场外', 'R2',
 '2026-01-01', '2099-12-31', '2026-01-01', '2099-12-31', 'MKT_DEMO', 'EXT_DEMO_004', 'DEMO',
 '开放', '场外', '不适用', '不适用', '否', '否',
 0.0000, '2026-01-01', '2026-01-01', '否', '正常类', 'R2', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 1),
('DEMO_AST_005', '演示存款005', '存款005', 'CASH', '银行存款', '活期存款', 'CNY', '演示发行人戊', '场外', 'R1',
 '2026-01-01', '2099-12-31', '2026-01-01', '2027-01-01', 'MKT_DEMO', 'EXT_DEMO_005', 'DEMO',
 '开放', '场外', '不适用', '不适用', '否', '否',
 0.0000, '2026-01-01', '2026-01-01', '否', '正常类', 'R1', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 1),
('DEMO_AST_006', '演示公司债006', '公司债006', 'BOND', '信用债', '公司债', 'CNY', '演示发行人己', '银行间', 'R3',
 '2026-01-01', '2099-12-31', '2026-01-01', '2029-12-31', 'MKT_DEMO', 'EXT_DEMO_006', 'DEMO',
 '开放', '主板', '固定利率', '不适用', '是', '否',
 0.8500, '2026-01-01', '2026-01-01', '否', '次级类', 'R3', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 1),
('DEMO_AST_007', '演示股票007', '股票007', 'EQUITY', '境内股票', '创业板', 'CNY', '演示发行人庚', '深交所', 'R4',
 '2026-01-01', '2099-12-31', '2026-01-01', '2099-12-31', 'MKT_DEMO', 'EXT_DEMO_007', 'DEMO',
 '开放', '创业板', '不适用', '普通股', '否', '否',
 0.0000, '2026-01-01', '2026-01-01', '否', '可疑类', 'R4', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 1),
('DEMO_AST_008', '演示基金008', '基金008', 'FUND', '公募基金', '债券型', 'CNY', '演示发行人辛', '场外', 'R2',
 '2026-01-01', '2099-12-31', '2026-01-01', '2099-12-31', 'MKT_DEMO', 'EXT_DEMO_008', 'DEMO',
 '开放', '场外', '不适用', '不适用', '否', '否',
 0.0000, '2026-01-01', '2026-01-01', '否', '损失类', 'R2', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 1);

-- ============================================================
-- 3. dwd_mkt_curve / dwd_mkt_curve_quote: 1 demo curve and 6 tenor points
-- ============================================================
INSERT INTO chdb.dwd_mkt_curve
(CURVE_ID, CURVE_NAME, CURVE_VARIETY, EFFECTFLAG, REMARK, INPUT_TYPE, CREATE_USER, CREATE_TIME, UPDATE_USER, UPDATE_TIME, _sign)
VALUES
('DEMO_CURVE_001', '演示国债收益率曲线', '国债', 'E', '演示曲线数据', '手工', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 1);

INSERT INTO chdb.dwd_mkt_curve_quote
(CURVE_ID, K_POINT, VALID_DATE, INVALID_DATE, YIELD, N_POINT, EFFECTFLAG, REMARK, INPUT_TYPE,
 DATASOURCE_TYPE, INT_CURVE_TYPE, CREATE_USER, CREATE_TIME, UPDATE_USER, UPDATE_TIME, _sign)
VALUES
('DEMO_CURVE_001', 1.00000000000000, '2026-12-30', NULL, 1.65000000000000, 1.00000000000000, 'E', '演示期限点1', '手工', 'DEMO', 'DEMO', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 1),
('DEMO_CURVE_001', 3.00000000000000, '2026-12-30', NULL, 1.77000000000000, 2.00000000000000, 'E', '演示期限点3', '手工', 'DEMO', 'DEMO', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 1),
('DEMO_CURVE_001', 6.00000000000000, '2026-12-30', NULL, 1.88000000000000, 3.00000000000000, 'E', '演示期限点6', '手工', 'DEMO', 'DEMO', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 1),
('DEMO_CURVE_001', 12.00000000000000, '2026-12-30', NULL, 1.95000000000000, 4.00000000000000, 'E', '演示期限点12', '手工', 'DEMO', 'DEMO', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 1),
('DEMO_CURVE_001', 36.00000000000000, '2026-12-30', NULL, 2.08000000000000, 5.00000000000000, 'E', '演示期限点36', '手工', 'DEMO', 'DEMO', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 1),
('DEMO_CURVE_001', 60.00000000000000, '2026-12-30', NULL, 2.15000000000000, 6.00000000000000, 'E', '演示期限点60', '手工', 'DEMO', 'DEMO', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 1);

-- ============================================================
-- 4. li_isup_point_val / dwd_risk_appetite: overview states (normal / warning / violation)
-- ============================================================
INSERT INTO chdb.li_isup_point_val
(PORTFOLIO_ID, IND_ID, SUP_DATE, SUP_FREQUENCY, SUP_VAL, SUP_STAT, SUP_UNITE_STAT, WARN_COND,
 APPROVE_COND, FOUL_COND, FOUL_DAYS, MATH_PROCESS, _sign, CREATE_USER, CREATE_TIME, CREATE_DEPT,
 UPDATE_USER, UPDATE_TIME, CON_FOUL_DAYS)
VALUES
('DEMO_PTL_001', 'IND_DEMO_001', '2026-12-30 09:00:00', '日终', '85.50', 'NORMAL', '正常', '>80', '>90', '>100', 0, '演示计算过程-正常', 1, 'padmin', '2026-12-30 09:00:00', 'ROOT', 'padmin', '2026-12-30 09:00:00', 0),
('DEMO_PTL_004', 'IND_DEMO_004', '2026-12-30 09:00:00', '日终', '35.00', 'NORMAL', '正常', '>80', '>90', '>100', 0, '演示计算过程-正常', 1, 'padmin', '2026-12-30 09:00:00', 'ROOT', 'padmin', '2026-12-30 09:00:00', 0),
('DEMO_PTL_002', 'IND_DEMO_002', '2026-12-30 09:00:00', '日终', '91.20', 'WARNING', '预警', '>80', '>90', '>100', 1, '演示计算过程-预警', 1, 'padmin', '2026-12-30 09:00:00', 'ROOT', 'padmin', '2026-12-30 09:00:00', 1),
('DEMO_PTL_005', 'IND_DEMO_001', '2026-12-30 09:00:00', '日终', '96.40', 'WARNING', '预警', '>80', '>90', '>100', 1, '演示计算过程-预警', 1, 'padmin', '2026-12-30 09:00:00', 'ROOT', 'padmin', '2026-12-30 09:00:00', 1),
('DEMO_PTL_003', 'IND_DEMO_003', '2026-12-30 09:00:00', '日终', '105.80', 'VIOLATION', '违规', '>85', '>95', '>100', 2, '演示计算过程-违规', 1, 'padmin', '2026-12-30 09:00:00', 'ROOT', 'padmin', '2026-12-30 09:00:00', 2),
('DEMO_PTL_001', 'IND_DEMO_004', '2026-12-30 09:00:00', '日终', '95.00', 'APPROVE', '审批', '>80', '>90', '>100', 0, '演示计算过程-审批', 1, 'padmin', '2026-12-30 09:00:00', 'ROOT', 'padmin', '2026-12-30 09:00:00', 0);

INSERT INTO chdb.dwd_risk_appetite
(PORT_ID, SEC_ID, VALID_DATE, IND_VALUE, IND_NAME, LIMIT_TYPE, LIMIT_UNIT, VIOLATE_LIMIT, IS_VIOLATE,
 WARN_LIMIT, IS_WARN, HOLDING_START, HOLDING_END, CREATE_USER, CREATE_TIME, UPDATE_USER, UPDATE_TIME,
 INPUT_TYPE, _sign)
VALUES
('DEMO_PTL_001', 'DEMO_AST_001', '2026-12-30', 45.0000, '演示风险偏好指标-正常', '上限', '万元', 100.0000, '否', 80.0000, '否', '2026-01-01', '2026-12-30', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '手工', 1),
('DEMO_PTL_002', 'DEMO_AST_002', '2026-12-30', 85.0000, '演示风险偏好指标-预警', '上限', '万元', 100.0000, '否', 80.0000, '是', '2026-01-01', '2026-12-30', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '手工', 1),
('DEMO_PTL_003', 'DEMO_AST_003', '2026-12-30', 120.0000, '演示风险偏好指标-违规', '上限', '万元', 100.0000, '是', 80.0000, '是', '2026-01-01', '2026-12-30', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '手工', 1),
('DEMO_PTL_005', 'DEMO_AST_006', '2026-12-30', 65.0000, '演示风险偏好指标-正常', '上限', '万元', 100.0000, '否', 80.0000, '否', '2026-01-01', '2026-12-30', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '手工', 1);

-- ============================================================
-- 5. tag_five_classify: 5 demo five-level classification rows (FUND_SORCE preserved)
-- ============================================================
INSERT INTO chdb.tag_five_classify
(SEC_ID, SEC_ABBR, PERIOD_REVIEW_RES, PERIOD_SCORE_RES, PORT_ID, FUND_SORCE, TYPE_STATUS, BATCH_DATE,
 ACCT_TYPE, VDATE, MDATE, CCY, SECFULL_NAME, PERIOD_REVIEW_TIME, CREATE_TIME, UPDATE_TIME,
 ASSET_MAN_DEPT, _sign)
VALUES
('DEMO_AST_001', '国债001', '1', 'A', 'DEMO_PTL_001', '自有资金', '已确认', '20261230', '账户类型A', '2026-12-30', '2031-01-01', 'CNY', '演示国债001全称', '2026-12-30 10:00:00', '2026-12-30 10:00:00', '2026-12-30 10:00:00', '资产管理部门A', 1),
('DEMO_AST_002', '金融债002', '2', 'B', 'DEMO_PTL_002', '理财资金', '已确认', '20261230', '账户类型A', '2026-12-30', '2030-06-30', 'CNY', '演示金融债002全称', '2026-12-30 10:00:00', '2026-12-30 10:00:00', '2026-12-30 10:00:00', '资产管理部门A', 1),
('DEMO_AST_003', '股票003', '3', 'B', 'DEMO_PTL_003', '自有资金', '待确认', '20261230', '账户类型B', '2026-12-30', '2031-01-01', 'CNY', '演示股票003全称', '2026-12-30 10:00:00', '2026-12-30 10:00:00', '2026-12-30 10:00:00', '资产管理部门B', 1),
('DEMO_AST_004', '基金004', '4', 'C', 'DEMO_PTL_004', '委托资金', '待确认', '20261230', '账户类型B', '2026-12-30', '2031-01-01', 'CNY', '演示基金004全称', '2026-12-30 10:00:00', '2026-12-30 10:00:00', '2026-12-30 10:00:00', '资产管理部门B', 1),
('DEMO_AST_005', '存款005', '5', 'C', 'DEMO_PTL_005', '理财资金', '已确认', '20261230', '账户类型C', '2026-12-30', '2027-01-01', 'CNY', '演示存款005全称', '2026-12-30 10:00:00', '2026-12-30 10:00:00', '2026-12-30 10:00:00', '资产管理部门C', 1);

-- ============================================================
-- 6. tag_three_batch / tag_three_summary / tag_three_list
-- ============================================================
INSERT INTO chdb.tag_three_batch
(BATCH, IS_VALID, _sign)
VALUES
('2026-12-30', '1', 1);

INSERT INTO chdb.tag_three_summary
(CUSTOMER_ID, BATCH, RISK_LEVEL, CUSTER_NAME, GROUP_COMPANY, LEAD_MANAGEMENT, RECOVE_BUS_BALANCE,
 FINAN_INVES_TOTAL, BAD_TOTAL, RISK_INFO, RESP_PERSON, MANAGE_PERSON, LEAD_PERSON, FINISH_TIME,
 FILLING_TIME, AMOUNT_CHANGE, REMARKS, CREATE_USER, CREATE_TIME, UPDATE_USER, UPDATE_TIME,
 IS_SUBMIT, _sign)
VALUES
('DEMO_CUST_001', '2026-12-30', '高风险', '演示客户甲', '演示集团', '演示牵头部门', 120.5000, 560.0000, 30.0000, '演示风险信息一', '演示责任人甲', '演示管理甲', '演示牵头甲', '2026-12-30', '2026-12-30 09:00:00', 15.5000, '演示汇总备注一', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '0', 1),
('DEMO_CUST_002', '2026-12-30', '中风险', '演示客户乙', '演示集团', '演示牵头部门', 80.0000, 420.0000, 12.0000, '演示风险信息二', '演示责任人乙', '演示管理乙', '演示牵头乙', '2026-12-30', '2026-12-30 09:00:00', -5.0000, '演示汇总备注二', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '0', 1),
('DEMO_CUST_003', '2026-12-30', '低风险', '演示客户丙', '演示集团', '演示牵头部门', 60.0000, 280.0000, 0.0000, '演示风险信息三', '演示责任人丙', '演示管理丙', '演示牵头丙', '2026-12-30', '2026-12-30 09:00:00', 8.0000, '演示汇总备注三', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '0', 1);

INSERT INTO chdb.tag_three_list
(CUSTOMER_ID, MARKET_ID, SEC_ID, BATCH, RISK_CLASS, CUSTER_NAME, GROUP_COMPANY, BUS_TYPE, BUS_NAME,
 LAST_PERIOD_BANLANCE, VDATE, MDATE, STOCK_BUS_EXPOSURE, ISNO_LOW_RISK, RESP_PERSON, MANAGE_PERSON,
 DEPARTMENT, LEAD_PERSON, REMARKS, CREATE_USER, CREATE_TIME, UPDATE_USER, UPDATE_TIME, IS_SUBMIT, _sign)
VALUES
('DEMO_CUST_001', 'MKT_DEMO', 'DEMO_AST_001', '2026-12-30', '高风险', '演示客户甲', '演示集团', 'BOND', '债券业务', 88.5000, '2026-01-01', '2031-01-01', 88.5000, '否', '演示责任人甲', '演示管理甲', '演示业务部门', '演示牵头甲', '演示明细备注一', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '0', 1),
('DEMO_CUST_001', 'MKT_DEMO', 'DEMO_AST_002', '2026-12-30', '高风险', '演示客户甲', '演示集团', 'BOND', '债券业务', 32.0000, '2026-01-01', '2030-06-30', 32.0000, '否', '演示责任人甲', '演示管理甲', '演示业务部门', '演示牵头甲', '演示明细备注二', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '0', 1),
('DEMO_CUST_002', 'MKT_DEMO', 'DEMO_AST_003', '2026-12-30', '中风险', '演示客户乙', '演示集团', 'EQUITY', '权益业务', 45.0000, '2026-01-01', '2031-01-01', 45.0000, '否', '演示责任人乙', '演示管理乙', '演示业务部门', '演示牵头乙', '演示明细备注三', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '0', 1),
('DEMO_CUST_002', 'MKT_DEMO', 'DEMO_AST_004', '2026-12-30', '中风险', '演示客户乙', '演示集团', 'FUND', '基金业务', 35.0000, '2026-01-01', '2031-01-01', 35.0000, '是', '演示责任人乙', '演示管理乙', '演示业务部门', '演示牵头乙', '演示明细备注四', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '0', 1),
('DEMO_CUST_003', 'MKT_DEMO', 'DEMO_AST_005', '2026-12-30', '低风险', '演示客户丙', '演示集团', 'CASH', '存款业务', 60.0000, '2026-01-01', '2027-01-01', 60.0000, '是', '演示责任人丙', '演示管理丙', '演示业务部门', '演示牵头丙', '演示明细备注五', 'padmin', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', '0', 1);
