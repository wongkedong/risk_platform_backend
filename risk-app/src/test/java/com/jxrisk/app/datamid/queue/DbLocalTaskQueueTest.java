package com.jxrisk.app.datamid.queue;

import com.jxdatamid.spi.infra.TaskQueueSpi;
import com.jxdatamid.spi.model.TaskState;
import com.jxrisk.app.platform.cache.CacheInvalidationService;
import com.jxrisk.app.platform.cache.CaffeineResultCache;
import com.jxdatamid.spi.infra.CacheEnvelope;
import com.jxrisk.app.platform.cache.CacheKeyBuilder;
import com.jxrisk.ext.api.DomainEvent;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;

import static org.assertj.core.api.Assertions.assertThat;

class DbLocalTaskQueueTest {

    private JdbcDataSource dataSource;
    private DbLocalTaskQueue queue;

    @BeforeEach
    void setUp() throws Exception {
        dataSource = new JdbcDataSource();
        dataSource.setURL("jdbc:h2:mem:queue_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1");
        dataSource.setUser("sa");
        dataSource.setPassword("");
        runMigrationScript();
        queue = new DbLocalTaskQueue(dataSource);
    }

    private void runMigrationScript() throws Exception {
        String script;
        try (var in = getClass().getResourceAsStream("/db/migration/V1_0_0__init_jx_acl_tables.sql")) {
            assertThat(in).isNotNull();
            script = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        StringBuilder cleaned = new StringBuilder();
        for (String line : script.split("\\R")) {
            String trimmed = line.trim();
            if (!trimmed.startsWith("--")) {
                cleaned.append(line).append('\n');
            }
        }
        try (Connection conn = dataSource.getConnection(); Statement st = conn.createStatement()) {
            for (String part : cleaned.toString().split(";")) {
                String sql = part.trim();
                if (!sql.isEmpty()) {
                    st.execute(sql);
                }
            }
        }
    }

    @Test
    void migrationScriptRunsCleanlyOnEmptyDatabaseWithFlyway() throws Exception {
        JdbcDataSource fresh = new JdbcDataSource();
        fresh.setURL("jdbc:h2:mem:flyway_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1");
        fresh.setUser("sa");
        fresh.setPassword("");

        var result = org.flywaydb.core.Flyway.configure()
                .dataSource(fresh)
                .locations("classpath:db/migration")
                .load()
                .migrate();
        assertThat(result.migrationsExecuted).isEqualTo(1);
        assertThat(result.success).isTrue();

        try (Connection conn = fresh.getConnection(); Statement st = conn.createStatement()) {
            for (String table : List.of("jx_acl_task", "jx_acl_idempotency", "jx_acl_cache_invalidation_log")) {
                try (ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM " + table)) {
                    assertThat(rs.next()).isTrue();
                }
            }
        }
    }

    @Test
    void enqueueIsIdempotentAndPollClaimsTaskWithCasProgress() {
        String first = queue.enqueue(submission("task-1", "etl-streaming", "idem-1"));
        String second = queue.enqueue(submission("task-2", "etl-streaming", "idem-1"));
        assertThat(first).isEqualTo("task-1");
        assertThat(second).isEqualTo("task-1");

        TaskQueueSpi.QueuedTask queued = queue.find("task-1").orElseThrow();
        assertThat(queued.state()).isEqualTo(TaskState.QUEUED);
        assertThat(queued.lockVersion()).isZero();
        assertThat(queued.payload()).containsEntry("bizDate", "2026-12-29");

        List<TaskQueueSpi.QueuedTask> claimed = queue.poll("etl-streaming", 10, "worker-1");
        assertThat(claimed).hasSize(1);
        assertThat(claimed.get(0).taskId()).isEqualTo("task-1");
        assertThat(claimed.get(0).state()).isEqualTo(TaskState.RUNNING);
        assertThat(claimed.get(0).lockVersion()).isEqualTo(1L);

        assertThat(queue.updateState("task-1", TaskState.RUNNING, TaskState.SUCCEEDED, 1L)).isTrue();
        TaskQueueSpi.QueuedTask succeeded = queue.find("task-1").orElseThrow();
        assertThat(succeeded.state()).isEqualTo(TaskState.SUCCEEDED);
        assertThat(succeeded.lockVersion()).isEqualTo(2L);
    }

    @Test
    void terminalTaskRejectsFurtherCasTransitions() {
        queue.enqueue(submission("task-terminal", "etl-streaming", null));
        queue.poll("etl-streaming", 1, "worker");
        assertThat(queue.updateState("task-terminal", TaskState.RUNNING, TaskState.SUCCEEDED, 1L)).isTrue();

        assertThat(queue.updateState("task-terminal", TaskState.SUCCEEDED, TaskState.RUNNING, 2L)).isFalse();
        assertThat(queue.updateState("task-terminal", TaskState.SUCCEEDED, TaskState.FAILED, 2L)).isFalse();
        TaskQueueSpi.QueuedTask task = queue.find("task-terminal").orElseThrow();
        assertThat(task.state()).isEqualTo(TaskState.SUCCEEDED);
        assertThat(task.lockVersion()).isEqualTo(2L);
        assertThat(TaskStateMachine.canTransition(TaskState.SUCCEEDED, TaskState.RUNNING)).isFalse();
        assertThat(TaskStateMachine.canTransition(TaskState.SUCCEEDED, TaskState.FAILED)).isFalse();
        assertThat(queue.cancel("task-terminal")).isFalse();
    }

    @Test
    void cancelQueuedTaskAndMarkFailed() {
        queue.enqueue(submission("task-cancel", "export-async", null));
        assertThat(queue.cancel("task-cancel")).isTrue();
        assertThat(queue.find("task-cancel").orElseThrow().state()).isEqualTo(TaskState.CANCELLED);
        assertThat(queue.updateState("task-cancel", TaskState.CANCELLED, TaskState.RUNNING, 1L)).isFalse();

        queue.enqueue(submission("task-fail", "fin-heavy", null));
        queue.poll("fin-heavy", 1, "worker");
        assertThat(queue.markFailed("task-fail", "30002", "row count mismatch")).isTrue();
        assertThat(queue.find("task-fail").orElseThrow().state()).isEqualTo(TaskState.FAILED);
    }

    @Test
    void isolatedExecutorsAreBoundedAndNeverCallerRuns() {
        IsolatedExecutorConfig config = new IsolatedExecutorConfig();
        try {
            assertThat(config.queueNames()).contains(IsolatedExecutorConfig.QUEUE_ETL_STREAMING,
                    IsolatedExecutorConfig.QUEUE_ETL_WHOLE_TASK,
                    IsolatedExecutorConfig.QUEUE_FIN_HEAVY,
                    IsolatedExecutorConfig.QUEUE_EXPORT_ASYNC);
            ThreadPoolExecutor pool = config.pool(IsolatedExecutorConfig.QUEUE_FIN_HEAVY);
            assertThat(pool.getQueue()).isInstanceOf(LinkedBlockingQueue.class);
            IsolatedExecutorConfig.PoolSpec spec = config.spec(IsolatedExecutorConfig.QUEUE_FIN_HEAVY);
            assertThat(pool.getQueue().remainingCapacity()).isEqualTo(spec.queueCapacity());
            assertThat(pool.getRejectedExecutionHandler()).isInstanceOf(ThreadPoolExecutor.AbortPolicy.class);
            assertThat(pool.getRejectedExecutionHandler()).isNotInstanceOf(ThreadPoolExecutor.CallerRunsPolicy.class);
        } finally {
            config.close();
        }
    }

    @Test
    void cacheInvalidationServiceLogsL1AndPersistsAudit() throws Exception {
        CaffeineResultCache cache = new CaffeineResultCache();
        String key = CacheKeyBuilder.build("default", "master", "asset", "list", "2026-12-29", "p1", Map.of());
        CacheEnvelope envelope = new CacheEnvelope(
                key, "default", "v1", "default", "master", "asset", "list", "2026-12-29", "p1",
                List.of("2026-12-29"), List.of("dwd_ast_info"), List.of("dwd_ast_info"),
                CacheKeyBuilder.paramDigest(Map.of()), Instant.now(), 120, "1", 0L, "row");
        cache.put(envelope);

        CacheInvalidationService service = new CacheInvalidationService(cache, dataSource);
        DomainEvent event = new DomainEvent(
                "evt-1", DomainEvent.EVENT_ETL_PLUGIN_LOAD, "JXDATAMID",
                DomainEvent.STATE_SUCCEEDED, "default", "2026-12-29",
                List.of("dwd_ast_info"), List.of(), List.of("dwd_ast_info"), Instant.now(), Map.of());
        CacheInvalidationService.InvalidationRecord record = service.handleEvent(event);

        assertThat(record.level()).isEqualTo("L1");
        assertThat(record.evictedCount()).isEqualTo(1L);
        assertThat(cache.get(key)).isEmpty();
        assertThat(service.history()).hasSize(1);

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT COUNT(*) FROM jx_acl_cache_invalidation_log WHERE event_id = ? AND invalidation_level = 'L1'")) {
            ps.setString(1, "evt-1");
            try (ResultSet rs = ps.executeQuery()) {
                assertThat(rs.next()).isTrue();
                assertThat(rs.getLong(1)).isEqualTo(1L);
            }
        }
    }

    private static TaskQueueSpi.QueueSubmission submission(String taskId, String queueName, String idempotencyKey) {
        return new TaskQueueSpi.QueueSubmission(
                taskId, "inst-" + taskId, null, queueName, "ETL_SAMPLE_A", idempotencyKey,
                Map.of("bizDate", "2026-12-29", "table", "dwd_ast_info"), 2);
    }
}
