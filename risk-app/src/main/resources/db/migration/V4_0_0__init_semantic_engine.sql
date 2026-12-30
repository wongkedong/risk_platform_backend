-- Phase 4A Task 2: declarative semantic view and metric metadata tables.
-- Interactive metadata lives in MySQL; ClickHouse is only referenced as a read-only
-- datasource target by semantic views. No legacy tables or columns are touched.

CREATE TABLE dm_semantic_view (
    id BIGINT NOT NULL AUTO_INCREMENT,
    view_code VARCHAR(64) NOT NULL,
    view_name VARCHAR(128) NOT NULL,
    description VARCHAR(500),
    datasource VARCHAR(16) NOT NULL DEFAULT 'mysql',
    table_name VARCHAR(128) NOT NULL,
    default_sort VARCHAR(255),
    required_permission VARCHAR(128),
    export_enabled TINYINT(1) NOT NULL DEFAULT 1,
    status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
    version_no INT NOT NULL DEFAULT 1,
    base_filter VARCHAR(500),
    created_by VARCHAR(64) NOT NULL DEFAULT 'system',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by VARCHAR(64) NOT NULL DEFAULT 'system',
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted TINYINT(1) NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_dm_semantic_view_code (view_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='声明式语义视图主表';

CREATE TABLE dm_semantic_field (
    id BIGINT NOT NULL AUTO_INCREMENT,
    view_code VARCHAR(64) NOT NULL,
    field_code VARCHAR(64) NOT NULL,
    physical_column VARCHAR(128) NOT NULL,
    display_name VARCHAR(128) NOT NULL,
    field_type VARCHAR(16) NOT NULL,
    aggregate_expr VARCHAR(255),
    dict_code VARCHAR(128),
    filterable TINYINT(1) NOT NULL DEFAULT 1,
    scale_no INT NOT NULL DEFAULT 2,
    column_width INT NOT NULL DEFAULT 120,
    sort_no INT NOT NULL DEFAULT 0,
    created_by VARCHAR(64) NOT NULL DEFAULT 'system',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by VARCHAR(64) NOT NULL DEFAULT 'system',
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_dm_semantic_field_code (view_code, field_code),
    KEY idx_dm_semantic_field_view (view_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='声明式语义字段与指标口径表';

-- ============================================================
-- Built-in semantic view 1: portfolio performance narrow-table KPI overview
-- ============================================================
INSERT INTO dm_semantic_view
(view_code, view_name, description, datasource, table_name, default_sort,
 required_permission, export_enabled, status, version_no, base_filter, created_by, updated_by)
VALUES
('v_portfolio_kpi_overview', '组合绩效指标概览', '基于 ClickHouse 绩效排名窄表的组合核心 KPI 视图',
 'clickhouse', 'ads_performance_rank_narrow', 'VALID_DATE DESC, PORT_ID ASC',
 'performance:winrate:view', 1, 'ACTIVE', 1, NULL, 'system', 'system');

INSERT INTO dm_semantic_field
(view_code, field_code, physical_column, display_name, field_type, aggregate_expr,
 dict_code, filterable, scale_no, column_width, sort_no, created_by, updated_by)
VALUES
('v_portfolio_kpi_overview', 'PORT_ID', 'PORT_ID', '组合代码', 'STRING', NULL, NULL, 1, 0, 140, 10, 'system', 'system'),
('v_portfolio_kpi_overview', 'VALID_DATE', 'VALID_DATE', '统计日期', 'DATE', NULL, NULL, 1, 0, 120, 20, 'system', 'system'),
('v_portfolio_kpi_overview', 'NET_CHANGE', 'NET_CHANGE', '净值变动', 'DECIMAL', NULL, NULL, 1, 4, 130, 30, 'system', 'system'),
('v_portfolio_kpi_overview', 'NET_CHANGE_PERCENT', 'NET_CHANGE_PERCENT', '净值变动率', 'DECIMAL', NULL, NULL, 1, 6, 130, 40, 'system', 'system'),
('v_portfolio_kpi_overview', 'TOTAL_RETURN', 'TOTAL_RETURN', '当日总收益', 'DECIMAL', NULL, NULL, 1, 2, 130, 50, 'system', 'system'),
('v_portfolio_kpi_overview', 'PORT_RETURN_1D', 'PORT_RETURN_1D', '当日收益率', 'DECIMAL', NULL, NULL, 1, 6, 130, 60, 'system', 'system'),
('v_portfolio_kpi_overview', 'PORT_RETURN_1Y', 'PORT_RETURN_1Y', '年化收益率', 'DECIMAL', NULL, NULL, 1, 6, 130, 70, 'system', 'system'),
('v_portfolio_kpi_overview', 'SHARPE_1M', 'SHARPE_1M', '夏普比(1月)', 'DECIMAL', NULL, NULL, 1, 4, 120, 80, 'system', 'system'),
('v_portfolio_kpi_overview', 'SHARPE_1Y', 'SHARPE_1Y', '夏普比(1年)', 'DECIMAL', NULL, NULL, 1, 4, 120, 90, 'system', 'system'),
('v_portfolio_kpi_overview', 'SHARP_RTIO_THIS', 'SHARP_RTIO_THIS', '夏普比(本周期)', 'DECIMAL', NULL, NULL, 1, 4, 120, 100, 'system', 'system'),
('v_portfolio_kpi_overview', 'WIN_RATE_1M', 'WIN_RATE_1M', '胜率(1月)', 'DECIMAL', NULL, NULL, 1, 4, 110, 110, 'system', 'system'),
('v_portfolio_kpi_overview', 'WIN_RATE_12M', 'WIN_RATE_12M', '胜率(12月)', 'DECIMAL', NULL, NULL, 1, 4, 110, 120, 'system', 'system'),
('v_portfolio_kpi_overview', 'WIN_RATE_1Y', 'WIN_RATE_1Y', '胜率(1年)', 'DECIMAL', NULL, NULL, 1, 4, 110, 130, 'system', 'system'),
('v_portfolio_kpi_overview', 'WIN_RATE_TIC', 'WIN_RATE_TIC', '胜率(本周期)', 'DECIMAL', NULL, NULL, 1, 4, 110, 140, 'system', 'system'),
('v_portfolio_kpi_overview', 'MAX_DRAWDOWN_1M', 'MAX_DRAWDOWN_1M', '最大回撤(1月)', 'DECIMAL', NULL, NULL, 1, 6, 130, 150, 'system', 'system'),
('v_portfolio_kpi_overview', 'MAX_DRAWDOWN_1Y', 'MAX_DRAWDOWN_1Y', '最大回撤(1年)', 'DECIMAL', NULL, NULL, 1, 6, 130, 160, 'system', 'system'),
('v_portfolio_kpi_overview', 'MAX_DRAWDOWN_TIC', 'MAX_DRAWDOWN_TIC', '最大回撤(本周期)', 'DECIMAL', NULL, NULL, 1, 6, 130, 170, 'system', 'system'),
('v_portfolio_kpi_overview', 'STD_1M', 'STD_1M', '标准差(1月)', 'DECIMAL', NULL, NULL, 1, 6, 120, 180, 'system', 'system'),
('v_portfolio_kpi_overview', 'SEMIVAR_1M', 'SEMIVAR_1M', '半方差(1月)', 'DECIMAL', NULL, NULL, 1, 6, 120, 190, 'system', 'system');

-- ============================================================
-- Built-in semantic view 2: monitoring alert detail feed
-- ============================================================
INSERT INTO dm_semantic_view
(view_code, view_name, description, datasource, table_name, default_sort,
 required_permission, export_enabled, status, version_no, base_filter, created_by, updated_by)
VALUES
('v_monitoring_alert_feed', '监控预警明细流', '基于 li_isup_point_val 的监控预警明细视图，默认过滤已折叠记录',
 'clickhouse', 'li_isup_point_val', 'SUP_DATE DESC, PORTFOLIO_ID ASC',
 'monitoring:runtime:view', 1, 'ACTIVE', 1, '_sign = 1', 'system', 'system');

INSERT INTO dm_semantic_field
(view_code, field_code, physical_column, display_name, field_type, aggregate_expr,
 dict_code, filterable, scale_no, column_width, sort_no, created_by, updated_by)
VALUES
('v_monitoring_alert_feed', 'PORTFOLIO_ID', 'PORTFOLIO_ID', '组合代码', 'STRING', NULL, NULL, 1, 0, 140, 10, 'system', 'system'),
('v_monitoring_alert_feed', 'IND_ID', 'IND_ID', '指标编号', 'STRING', NULL, NULL, 1, 0, 140, 20, 'system', 'system'),
('v_monitoring_alert_feed', 'SUP_DATE', 'SUP_DATE', '监督日期', 'DATE', NULL, NULL, 1, 0, 160, 30, 'system', 'system'),
('v_monitoring_alert_feed', 'SUP_FREQUENCY', 'SUP_FREQUENCY', '监督频率', 'STRING', NULL, NULL, 1, 0, 110, 40, 'system', 'system'),
('v_monitoring_alert_feed', 'SUP_VAL', 'SUP_VAL', '监督值', 'STRING', NULL, NULL, 1, 0, 130, 50, 'system', 'system'),
('v_monitoring_alert_feed', 'SUP_STAT', 'SUP_STAT', '监控状态', 'ENUM', NULL, 'sys:LOG_LEVEL', 1, 0, 120, 60, 'system', 'system'),
('v_monitoring_alert_feed', 'SUP_UNITE_STAT', 'SUP_UNITE_STAT', '联合监控状态', 'ENUM', NULL, 'sys:RISK_LEVEL', 1, 0, 130, 70, 'system', 'system');
