-- ============================================================
-- Phase 4A Task 1: ClickHouse 主题窄表与物化视图（预聚合）
-- 只新增 ads_* 窄表与 mv_* 物化视图，不修改现有宽表 DDL。
-- MySQL 仍是交互式配置存储，ClickHouse 仅承接列式分析与预聚合。
-- ============================================================
CREATE DATABASE IF NOT EXISTS chdb;

-- ------------------------------------------------------------
-- 1) 监控概览日汇总：按 (SUP_DATE, SUP_FREQUENCY, SUP_STAT) 预聚合
--    源表：li_isup_point_val (CollapsingMergeTree)
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS chdb.ads_monitoring_overview_daily
(
    `SUP_DATE` Date COMMENT '监督日期',
    `SUP_FREQUENCY` String COMMENT '监督频率(日间，日终)',
    `SUP_STAT` String COMMENT '监控状态',
    `POINT_CNT` AggregateFunction(count, UInt64) COMMENT '监测点数量状态',
    `PORTFOLIO_UNIQ` AggregateFunction(uniqExact, String) COMMENT '组合去重状态',
    `IND_UNIQ` AggregateFunction(uniqExact, String) COMMENT '指标去重状态'
)
ENGINE = AggregatingMergeTree()
PARTITION BY toYYYYMM(SUP_DATE)
ORDER BY (SUP_DATE, SUP_FREQUENCY, SUP_STAT)
SETTINGS index_granularity = 8192;

CREATE MATERIALIZED VIEW IF NOT EXISTS chdb.mv_monitoring_overview_daily
TO chdb.ads_monitoring_overview_daily
AS
SELECT
    SUP_DATE AS SUP_DATE,
    SUP_FREQUENCY AS SUP_FREQUENCY,
    SUP_STAT AS SUP_STAT,
    countState() AS POINT_CNT,
    uniqExactState(PORTFOLIO_ID) AS PORTFOLIO_UNIQ,
    uniqExactState(IND_ID) AS IND_UNIQ
FROM
(
    SELECT
        toDate(SUP_DATE) AS SUP_DATE,
        SUP_FREQUENCY AS SUP_FREQUENCY,
        SUP_STAT AS SUP_STAT,
        PORTFOLIO_ID AS PORTFOLIO_ID,
        IND_ID AS IND_ID
    FROM chdb.li_isup_point_val
    WHERE _sign = 1
)
GROUP BY SUP_DATE, SUP_FREQUENCY, SUP_STAT;

-- ------------------------------------------------------------
-- 2) 绩效排名窄表：从 558 列 tag_ptl_perform_daily 与 483 列
--    tag_ptl_risk_daily 抽取核心 18 个高频展示指标（不含 PORT_ID/VALID_DATE），
--    按 toYYYYMM(VALID_DATE) 分区，避免扫描 500 列级宽表。
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS chdb.ads_performance_rank_narrow
(
    `PORT_ID` String COMMENT '组合代码',
    `VALID_DATE` Date COMMENT '统计日期',
    `NET_CHANGE` Nullable(Decimal(30, 4)) COMMENT '净值变动',
    `NET_CHANGE_PERCENT` Nullable(Decimal(30, 14)) COMMENT '净值变动率',
    `TOTAL_RETURN` Nullable(Decimal(30, 4)) COMMENT '当日总收益(元)',
    `PORT_RETURN_1D` Nullable(Decimal(30, 14)) COMMENT '当日组合收益率',
    `PORT_RETURN_1Y` Nullable(Decimal(30, 14)) COMMENT '组合收益率(今年以来)',
    `SHARPE_1M` Nullable(Decimal(30, 14)) COMMENT '夏普比(本月)',
    `SHARPE_1Y` Nullable(Decimal(30, 14)) COMMENT '夏普比(本年以来)',
    `SHARP_RTIO_THIS` Nullable(Decimal(30, 14)) COMMENT '夏普比(本投资周期)',
    `WIN_RATE_1M` Nullable(Decimal(30, 14)) COMMENT '胜率(1月)',
    `WIN_RATE_12M` Nullable(Decimal(30, 14)) COMMENT '胜率(12月)',
    `WIN_RATE_1Y` Nullable(Decimal(30, 14)) COMMENT '胜率(本年)',
    `WIN_RATE_TIC` Nullable(Decimal(30, 14)) COMMENT '胜率-本投资周期',
    `MAX_DRAWDOWN_1M` Nullable(Decimal(30, 14)) COMMENT '最大回撤(1月)',
    `MAX_DRAWDOWN_1Y` Nullable(Decimal(30, 14)) COMMENT '最大回撤(1年)',
    `MAX_DRAWDOWN_TIC` Nullable(Decimal(30, 14)) COMMENT '最大回撤-本投资周期',
    `MAXDD_AMT_1M` Nullable(Decimal(30, 4)) COMMENT '最大回撤金额(1月)',
    `STD_1M` Nullable(Decimal(30, 14)) COMMENT '标准差(1月)',
    `SEMIVAR_1M` Nullable(Decimal(30, 14)) COMMENT '半方差(1月)'
)
ENGINE = MergeTree()
PARTITION BY toYYYYMM(VALID_DATE)
ORDER BY (PORT_ID, VALID_DATE)
SETTINGS index_granularity = 8192;

CREATE MATERIALIZED VIEW IF NOT EXISTS chdb.mv_performance_rank_narrow
TO chdb.ads_performance_rank_narrow
AS
SELECT
    PORT_ID AS PORT_ID,
    VALID_DATE AS VALID_DATE,
    NET_CHANGE AS NET_CHANGE,
    NET_CHANGE_PERCENT AS NET_CHANGE_PERCENT,
    TOTAL_RETURN AS TOTAL_RETURN,
    PORT_RETURN_1D AS PORT_RETURN_1D,
    PORT_RETURN_1Y AS PORT_RETURN_1Y,
    SHARPE_1M AS SHARPE_1M,
    SHARPE_1Y AS SHARPE_1Y,
    SHARP_RTIO_THIS AS SHARP_RTIO_THIS,
    CAST(NULL AS Nullable(Decimal(30, 14))) AS WIN_RATE_1M,
    CAST(NULL AS Nullable(Decimal(30, 14))) AS WIN_RATE_12M,
    CAST(NULL AS Nullable(Decimal(30, 14))) AS WIN_RATE_1Y,
    CAST(NULL AS Nullable(Decimal(30, 14))) AS WIN_RATE_TIC,
    CAST(NULL AS Nullable(Decimal(30, 14))) AS MAX_DRAWDOWN_1M,
    CAST(NULL AS Nullable(Decimal(30, 14))) AS MAX_DRAWDOWN_1Y,
    CAST(NULL AS Nullable(Decimal(30, 14))) AS MAX_DRAWDOWN_TIC,
    CAST(NULL AS Nullable(Decimal(30, 4))) AS MAXDD_AMT_1M,
    CAST(NULL AS Nullable(Decimal(30, 14))) AS STD_1M,
    CAST(NULL AS Nullable(Decimal(30, 14))) AS SEMIVAR_1M
FROM chdb.tag_ptl_perform_daily
WHERE _sign = 1;

-- 风险日表使用独立物化视图写入同一窄表，读路径按 (PORT_ID, VALID_DATE) 聚合
CREATE MATERIALIZED VIEW IF NOT EXISTS chdb.mv_performance_rank_narrow_risk
TO chdb.ads_performance_rank_narrow
AS
SELECT
    PORT_ID AS PORT_ID,
    VALID_DATE AS VALID_DATE,
    CAST(NULL AS Nullable(Decimal(30, 4))) AS NET_CHANGE,
    CAST(NULL AS Nullable(Decimal(30, 14))) AS NET_CHANGE_PERCENT,
    CAST(NULL AS Nullable(Decimal(30, 4))) AS TOTAL_RETURN,
    CAST(NULL AS Nullable(Decimal(30, 14))) AS PORT_RETURN_1D,
    CAST(NULL AS Nullable(Decimal(30, 14))) AS PORT_RETURN_1Y,
    CAST(NULL AS Nullable(Decimal(30, 14))) AS SHARPE_1M,
    CAST(NULL AS Nullable(Decimal(30, 14))) AS SHARPE_1Y,
    CAST(NULL AS Nullable(Decimal(30, 14))) AS SHARP_RTIO_THIS,
    WIN_RATE_1M AS WIN_RATE_1M,
    WIN_RATE_12M AS WIN_RATE_12M,
    WIN_RATE_1Y AS WIN_RATE_1Y,
    WIN_RATE_TIC AS WIN_RATE_TIC,
    MAX_DRAWDOWN_1M AS MAX_DRAWDOWN_1M,
    MAX_DRAWDOWN_1Y AS MAX_DRAWDOWN_1Y,
    MAX_DRAWDOWN_TIC AS MAX_DRAWDOWN_TIC,
    MAXDD_AMT_1M AS MAXDD_AMT_1M,
    STD_1M AS STD_1M,
    SEMIVAR_1M AS SEMIVAR_1M
FROM chdb.tag_ptl_risk_daily
WHERE _sign = 1;

-- ------------------------------------------------------------
-- 3) 五级分类日汇总：按 (BATCH_DATE, FUND_SORCE, PERIOD_REVIEW_RES)
--    预聚合资产笔数与余额。源表：tag_five_classify_his。
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS chdb.ads_fivelevel_summary_daily
(
    `BATCH_DATE` String COMMENT '批次日期',
    `FUND_SORCE` String COMMENT '资金来源',
    `PERIOD_REVIEW_RES` String COMMENT '本期复核结果',
    `ASSET_CNT` UInt64 COMMENT '资产笔数',
    `BALANCE_SUM` Decimal(38, 4) COMMENT '业务余额合计'
)
ENGINE = SummingMergeTree()
ORDER BY (BATCH_DATE, FUND_SORCE, PERIOD_REVIEW_RES)
SETTINGS index_granularity = 8192;

CREATE MATERIALIZED VIEW IF NOT EXISTS chdb.mv_fivelevel_summary_daily
TO chdb.ads_fivelevel_summary_daily
AS
SELECT
    BATCH_DATE AS BATCH_DATE,
    FUND_SORCE AS FUND_SORCE,
    PERIOD_REVIEW_RES AS PERIOD_REVIEW_RES,
    countIf(_sign = 1) AS ASSET_CNT,
    sumIf(ifNull(BUS_BALANCE, toDecimal64(0, 4)), _sign = 1) AS BALANCE_SUM
FROM
(
    SELECT
        BATCH_DATE AS BATCH_DATE,
        FUND_SORCE AS FUND_SORCE,
        ifNull(PERIOD_REVIEW_RES, '') AS PERIOD_REVIEW_RES,
        BUS_BALANCE AS BUS_BALANCE,
        _sign AS _sign
    FROM chdb.tag_five_classify_his
)
GROUP BY BATCH_DATE, FUND_SORCE, PERIOD_REVIEW_RES;

-- ------------------------------------------------------------
-- 4) 压测摘要窄表：按 (TEST_ID, PORT_ID) 抽取核心 12 列摘要指标
--    源表：tag_st_port_ind_value。
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS chdb.ads_stresstest_summary
(
    `TEST_ID` String COMMENT '报告代码',
    `PORT_ID` String COMMENT '产品代码',
    `NET_ASSET` Nullable(Decimal(30, 4)) COMMENT '净资产',
    `NV_FALL_AMT_LIGHT` Nullable(Decimal(30, 4)) COMMENT '净值下跌金额（轻度）',
    `NV_FALL_AMT_MIDDLE` Nullable(Decimal(30, 4)) COMMENT '净值下跌金额（中度）',
    `NV_FALL_AMT_HEAVY` Nullable(Decimal(30, 4)) COMMENT '净值下跌金额（重度）',
    `NET_VALUE_FALL_LIGHT` Nullable(Decimal(30, 14)) COMMENT '净值下跌幅度（轻度）',
    `NET_VALUE_FALL_MIDDLE` Nullable(Decimal(30, 14)) COMMENT '净值下跌幅度（中度）',
    `NET_VALUE_FALL_HEAVY` Nullable(Decimal(30, 14)) COMMENT '净值下跌幅度（重度）',
    `FLOW_COMP_IND_LIGHT` Nullable(Decimal(30, 14)) COMMENT '流动性综合指标（轻度）',
    `FLOW_COMP_IND_MIDDLE` Nullable(Decimal(30, 14)) COMMENT '流动性综合指标（中度）',
    `FLOW_COMP_IND_HEAVY` Nullable(Decimal(30, 14)) COMMENT '流动性综合指标（重度）'
)
ENGINE = MergeTree()
ORDER BY (TEST_ID, PORT_ID)
SETTINGS index_granularity = 8192;

CREATE MATERIALIZED VIEW IF NOT EXISTS chdb.mv_stresstest_summary
TO chdb.ads_stresstest_summary
AS
SELECT
    TEST_ID AS TEST_ID,
    PORT_ID AS PORT_ID,
    any(NET_ASSET) AS NET_ASSET,
    any(NV_FALL_AMT_LIGHT) AS NV_FALL_AMT_LIGHT,
    any(NV_FALL_AMT_MIDDLE) AS NV_FALL_AMT_MIDDLE,
    any(NV_FALL_AMT_HEAVY) AS NV_FALL_AMT_HEAVY,
    any(NET_VALUE_FALL_LIGHT) AS NET_VALUE_FALL_LIGHT,
    any(NET_VALUE_FALL_MIDDLE) AS NET_VALUE_FALL_MIDDLE,
    any(NET_VALUE_FALL_HEAVY) AS NET_VALUE_FALL_HEAVY,
    any(FLOW_COMP_IND_LIGHT) AS FLOW_COMP_IND_LIGHT,
    any(FLOW_COMP_IND_MIDDLE) AS FLOW_COMP_IND_MIDDLE,
    any(FLOW_COMP_IND_HEAVY) AS FLOW_COMP_IND_HEAVY
FROM chdb.tag_st_port_ind_value
WHERE _sign = 1
GROUP BY TEST_ID, PORT_ID;
