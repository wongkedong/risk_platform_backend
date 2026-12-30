-- Phase 3D Task 1: clean new-standard MySQL stress-test configuration and task tables.
-- Every table uses utf8mb4_0900_ai_ci, standard audit columns (created_by/created_at/updated_by/updated_at)
-- and logical deletion (deleted). No legacy stt_*, tag_zjx*, st_ind_sub, scene_template* or scene_redeem_rate tables.

CREATE TABLE IF NOT EXISTS st_scenario (
    id BIGINT NOT NULL AUTO_INCREMENT,
    scenario_code VARCHAR(64) NOT NULL,
    scenario_name VARCHAR(128) NOT NULL,
    scenario_type VARCHAR(32) NOT NULL,
    shock_params_json JSON NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
    created_by VARCHAR(64) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by VARCHAR(64) NOT NULL,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted TINYINT(1) NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_st_scenario_code (scenario_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='压测情景主表';

CREATE TABLE IF NOT EXISTS st_template (
    id BIGINT NOT NULL AUTO_INCREMENT,
    template_code VARCHAR(64) NOT NULL,
    template_name VARCHAR(128) NOT NULL,
    scenario_ids_json JSON NOT NULL,
    output_indicators_json JSON NOT NULL,
    port_ids_json JSON NOT NULL,
    is_default TINYINT(1) NOT NULL DEFAULT 0,
    created_by VARCHAR(64) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by VARCHAR(64) NOT NULL,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted TINYINT(1) NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_st_template_code (template_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='压测模板表';

CREATE TABLE IF NOT EXISTS st_liquidity_coeff (
    id BIGINT NOT NULL AUTO_INCREMENT,
    asset_class VARCHAR(64) NOT NULL,
    term_bucket VARCHAR(32) NOT NULL,
    conversion_coeff DECIMAL(18, 6) NOT NULL,
    redemption_shock_rate DECIMAL(18, 6) NOT NULL,
    effective_date DATE NOT NULL,
    created_by VARCHAR(64) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by VARCHAR(64) NOT NULL,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted TINYINT(1) NOT NULL DEFAULT 0,
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='流动性折算与赎回率系数表';

CREATE INDEX idx_st_liquidity_coeff_class ON st_liquidity_coeff (asset_class, term_bucket, effective_date);

CREATE TABLE IF NOT EXISTS st_task_run (
    id BIGINT NOT NULL AUTO_INCREMENT,
    task_id VARCHAR(64) NOT NULL,
    template_snapshot_json JSON NOT NULL,
    scenario_snapshot_json JSON NOT NULL,
    biz_date DATE NOT NULL,
    port_ids_json JSON NOT NULL,
    engine_type VARCHAR(32) NOT NULL,
    status VARCHAR(24) NOT NULL,
    progress INT NOT NULL DEFAULT 0,
    error_message VARCHAR(1000),
    duration_ms BIGINT,
    created_by VARCHAR(64) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by VARCHAR(64) NOT NULL,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted TINYINT(1) NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_st_task_run_task_id (task_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='压测任务实例表';

CREATE INDEX idx_st_task_run_status ON st_task_run (status, biz_date);

CREATE TABLE IF NOT EXISTS st_factor_calc_preset (
    id BIGINT NOT NULL AUTO_INCREMENT,
    preset_code VARCHAR(64) NOT NULL,
    preset_name VARCHAR(128) NOT NULL,
    params_json JSON NOT NULL,
    created_by VARCHAR(64) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by VARCHAR(64) NOT NULL,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted TINYINT(1) NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_st_factor_calc_preset_code (preset_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='风险因子敏感度试算预设表';
