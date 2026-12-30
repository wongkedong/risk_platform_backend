-- Phase 4A Task 3: data quality probe rules/results and standard config-pack history tables.
-- Interactive metadata/results live in MySQL only. No legacy table or column is touched.

CREATE TABLE sys_dq_rule (
    id BIGINT NOT NULL AUTO_INCREMENT,
    rule_code VARCHAR(64) NOT NULL,
    rule_name VARCHAR(128) NOT NULL,
    rule_type VARCHAR(64) NOT NULL,
    target_table VARCHAR(128),
    target_column VARCHAR(128),
    threshold DECIMAL(18, 6),
    params_json TEXT,
    severity VARCHAR(16) NOT NULL DEFAULT 'HIGH',
    enabled TINYINT(1) NOT NULL DEFAULT 1,
    created_by VARCHAR(64) NOT NULL DEFAULT 'system',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by VARCHAR(64) NOT NULL DEFAULT 'system',
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted TINYINT(1) NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_sys_dq_rule_code (rule_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='入湖数据质量探针规则表';

CREATE TABLE sys_dq_run_log (
    id BIGINT NOT NULL AUTO_INCREMENT,
    run_id VARCHAR(64) NOT NULL,
    rule_id BIGINT,
    rule_code VARCHAR(64) NOT NULL,
    rule_name VARCHAR(128),
    rule_type VARCHAR(64),
    biz_date DATE NOT NULL,
    status VARCHAR(16) NOT NULL,
    checked_count BIGINT NOT NULL DEFAULT 0,
    failed_count BIGINT NOT NULL DEFAULT 0,
    detail_json TEXT,
    duration_ms BIGINT NOT NULL DEFAULT 0,
    trigger_type VARCHAR(16) NOT NULL DEFAULT 'MANUAL',
    run_by VARCHAR(64) NOT NULL DEFAULT 'system',
    started_at TIMESTAMP NULL,
    finished_at TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_sys_dq_run_log_run_id (run_id),
    KEY idx_sys_dq_run_log_biz_date (biz_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='入湖数据质量探针巡检结果表';

CREATE TABLE sys_config_pack_history (
    id BIGINT NOT NULL AUTO_INCREMENT,
    pack_name VARCHAR(128),
    schema_version VARCHAR(32) NOT NULL DEFAULT '1.0',
    checksum VARCHAR(64),
    operation VARCHAR(16) NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'SUCCEEDED',
    summary_json TEXT,
    pack_json MEDIUMTEXT,
    snapshot_json MEDIUMTEXT,
    operated_by VARCHAR(64) NOT NULL DEFAULT 'system',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    rolled_back TINYINT(1) NOT NULL DEFAULT 0,
    rolled_back_at TIMESTAMP NULL,
    rollback_of_history_id BIGINT,
    PRIMARY KEY (id),
    KEY idx_sys_config_pack_history_operation (operation, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='标品配置包导入导出历史与回滚快照表';

-- Built-in financial inbound data quality rules (out-of-the-box).
INSERT INTO sys_dq_rule
(rule_code, rule_name, rule_type, target_table, target_column, threshold, params_json, severity, enabled, created_by, updated_by)
VALUES
('DQ_MISSING_VALUATION', '缺估值检测', 'MISSING_VALUATION', 'dwd_val_detail', 'PORT_ID', NULL,
 '{"portfolioTable":"dwd_ptl_info","dateColumn":"VALID_DATE","portfolioIdColumn":"PORT_ID"}', 'HIGH', 1, 'system', 'system'),
('DQ_DUPLICATE_PK', '主键重复检测', 'DUPLICATE_PRIMARY_KEY', 'dwd_val_detail', 'SEC_ID,PORT_ID,VALID_DATE', NULL,
 '{"keyColumns":["SEC_ID","PORT_ID","VALID_DATE"],"dateColumn":"VALID_DATE"}', 'HIGH', 1, 'system', 'system'),
('DQ_NULL_RATE_SPIKE', '关键列空值率突增检测', 'NULL_RATE_SPIKE', 'dwd_val_detail', 'SEC_ID,PORT_ID,FULL_MV', 0.100000,
 '{"columns":["SEC_ID","PORT_ID","FULL_MV"],"dateColumn":"VALID_DATE","minRate":0.05,"spikeDelta":0.10}', 'MEDIUM', 1, 'system', 'system'),
('DQ_PLATFORM_DATE_CONSISTENCY', '双平台日一致性检测', 'PLATFORM_DATE_CONSISTENCY', 'sys_date', 'CUR_DATE', NULL,
 '{"leftTable":"sys_date","rightTable":"jxu_sys_date"}', 'HIGH', 1, 'system', 'system');
