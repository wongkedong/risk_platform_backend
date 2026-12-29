-- Phase 1 Task 3: lightweight ACL governance tables.
-- Only new jx_acl_* tables are created here; legacy jxd_*/adpt_*/cjc_* tables are never touched.

CREATE TABLE jx_acl_task (
    task_id VARCHAR(64) NOT NULL,
    instance_id VARCHAR(64),
    parent_instance_id VARCHAR(64),
    queue_name VARCHAR(64) NOT NULL,
    task_type VARCHAR(64),
    state VARCHAR(32) NOT NULL,
    progress_percent INT NOT NULL DEFAULT 0,
    idempotency_key VARCHAR(128),
    biz_date VARCHAR(16),
    payload_json TEXT,
    result_ref_json TEXT,
    error_code VARCHAR(32),
    error_message VARCHAR(1000),
    retry_count INT NOT NULL DEFAULT 0,
    max_retry INT NOT NULL DEFAULT 0,
    lock_version BIGINT NOT NULL DEFAULT 0,
    lease_expire_at TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (task_id)
);

CREATE INDEX idx_jx_acl_task_queue_state ON jx_acl_task (queue_name, state);
CREATE INDEX idx_jx_acl_task_idempotency ON jx_acl_task (idempotency_key);

CREATE TABLE jx_acl_idempotency (
    idempotency_key VARCHAR(128) NOT NULL,
    scope VARCHAR(64),
    task_id VARCHAR(64) NOT NULL,
    request_digest VARCHAR(128),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expire_at TIMESTAMP NULL,
    PRIMARY KEY (idempotency_key)
);

CREATE INDEX idx_jx_acl_idempotency_task ON jx_acl_idempotency (task_id);

CREATE TABLE jx_acl_cache_invalidation_log (
    id BIGINT NOT NULL AUTO_INCREMENT,
    event_id VARCHAR(128),
    event_type VARCHAR(64),
    namespace VARCHAR(128),
    invalidation_level VARCHAR(16),
    affected_tables TEXT,
    affected_dates TEXT,
    model_refs TEXT,
    tags TEXT,
    evicted_count BIGINT NOT NULL DEFAULT 0,
    forced_epoch BIGINT,
    reason VARCHAR(512),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id)
);

CREATE INDEX idx_jx_acl_cache_invalidation_event ON jx_acl_cache_invalidation_log (event_id);
CREATE INDEX idx_jx_acl_cache_invalidation_namespace ON jx_acl_cache_invalidation_log (namespace);
