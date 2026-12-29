package com.jxrisk.app.platform.event;

import com.jxdatamid.spi.infra.CacheEnvelope;
import com.jxdatamid.plugin.dialect.clickhouse.ClickHouseCollapseWriter;
import com.jxrisk.app.platform.cache.CacheInvalidationService;
import com.jxrisk.app.platform.cache.CacheKeyBuilder;
import com.jxrisk.app.platform.cache.CaffeineResultCache;
import com.jxrisk.ext.api.DomainEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class DomainEventBridgeTest {

    private static final String JDBC_URL = "jdbc:h2:mem:event_bridge_"
            + UUID.randomUUID().toString().replace("-", "") + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
    private static final String BIZ_DATE = "2026-12-29";

    static {
        initializeDatabase();
    }

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) {
        registry.add("jxdatamid.metadata.jdbc-url", () -> JDBC_URL);
        registry.add("jxdatamid.metadata.username", () -> "sa");
        registry.add("jxdatamid.metadata.password", () -> "");
        registry.add("acl.persistence.jdbc-url", () -> JDBC_URL);
        registry.add("acl.persistence.username", () -> "sa");
        registry.add("acl.persistence.password", () -> "");
        registry.add("spring.flyway.enabled", () -> "false");
        registry.add("platform.security.jwt.secret",
                () -> "test-platform-jwt-secret-0123456789abcdefghijklmnopqrstuvwxyz");
        registry.add("platform.security.captcha.enabled", () -> "false");
        registry.add("jxdatamid.plugin-dir", () -> "./target/event-bridge-empty-plugins");
    }

    @Autowired
    private DomainEventPublisher domainEventPublisher;

    @Autowired
    private CaffeineResultCache resultCache;

    @Autowired
    private CacheInvalidationService cacheInvalidationService;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private DataSource primaryDataSource;

    @Autowired
    @Qualifier("clickHouseDataSource")
    private DataSource clickHouseDataSource;

    @Autowired
    @Qualifier("clickHouseJdbcTemplate")
    private JdbcTemplate clickHouseJdbcTemplate;

    @Autowired
    private ClickHouseCollapseWriter clickHouseCollapseWriter;

    private TransactionTemplate transactionTemplate;

    @BeforeEach
    void setUp() {
        transactionTemplate = new TransactionTemplate(transactionManager);
        resultCache.evictByNamespace("default");
        cacheInvalidationService.clearHistory();
        JdbcTemplate jdbc = new JdbcTemplate(primaryDataSource);
        jdbc.update("DELETE FROM jx_acl_cache_invalidation_log");
    }

    @Test
    void t3a_1_02_commitTriggersL1InvalidationAndAuditLog() {
        String key = putCachedPortfolio("default", "ptl-1");

        DomainEvent event = event("evt-commit-1");
        transactionTemplate.executeWithoutResult(status -> domainEventPublisher.publishAfterCommit(event));

        assertThat(resultCache.get(key)).isEmpty();
        assertThat(cacheInvalidationService.getHistory())
                .anyMatch(r -> "evt-commit-1".equals(r.eventId())
                        && "L1".equals(r.level())
                        && r.evictedCount() >= 1L);
        JdbcTemplate jdbc = new JdbcTemplate(primaryDataSource);
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM jx_acl_cache_invalidation_log WHERE event_id = ? AND invalidation_level = 'L1'",
                Integer.class, "evt-commit-1");
        assertThat(count).isEqualTo(1);
    }

    @Test
    void t3a_1_02_rollbackDoesNotTriggerInvalidation() {
        String key = putCachedPortfolio("default", "ptl-2");

        DomainEvent event = event("evt-rollback-1");
        assertThatThrownBy(() -> transactionTemplate.executeWithoutResult(status -> {
            domainEventPublisher.publishAfterCommit(event);
            throw new IllegalStateException("force rollback");
        })).isInstanceOf(IllegalStateException.class);

        assertThat(resultCache.get(key)).isPresent();
        assertThat(cacheInvalidationService.getHistory())
                .noneMatch(r -> "evt-rollback-1".equals(r.eventId()));
        JdbcTemplate jdbc = new JdbcTemplate(primaryDataSource);
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM jx_acl_cache_invalidation_log WHERE event_id = ?",
                Integer.class, "evt-rollback-1");
        assertThat(count).isZero();
    }

    @Test
    void t3a_1_02_withoutTransactionPublishesSynchronously() {
        String key = putCachedPortfolio("default", "ptl-3");
        domainEventPublisher.publishAfterCommit(event("evt-no-tx-1"));

        assertThat(resultCache.get(key)).isEmpty();
        assertThat(cacheInvalidationService.getHistory())
                .anyMatch(r -> "evt-no-tx-1".equals(r.eventId()) && "L1".equals(r.level()));
    }

    @Test
    void clickHouseBeansAreRegisteredSeparatelyFromPrimaryMysqlDataSource() {
        assertThat(clickHouseDataSource).isNotNull();
        assertThat(primaryDataSource).isNotNull();
        assertThat(clickHouseDataSource).isNotSameAs(primaryDataSource);
        assertThat(clickHouseJdbcTemplate).isNotNull();
        assertThat(clickHouseCollapseWriter).isNotNull();
    }

    private String putCachedPortfolio(String namespace, String primaryKey) {
        String key = CacheKeyBuilder.build("t1", "masterdata", "portfolio", "detail", BIZ_DATE, primaryKey, Map.of());
        CacheEnvelope envelope = new CacheEnvelope(
                key, namespace, "v1", "t1", "masterdata", "portfolio", "detail", BIZ_DATE, primaryKey,
                List.of(BIZ_DATE), List.of("dwd_ptl_info"), List.of("dwd_ptl_info"),
                CacheKeyBuilder.paramDigest(Map.of()), Instant.now(), 120, "1", 0L, "portfolio-row");
        resultCache.put(envelope);
        assertThat(resultCache.get(key)).isPresent();
        return key;
    }

    private static DomainEvent event(String eventId) {
        return new DomainEvent(
                eventId,
                "MASTERDATA_PORTFOLIO_CHANGED",
                "MASTERDATA",
                DomainEvent.STATE_SUCCEEDED,
                "default",
                BIZ_DATE,
                List.of("dwd_ptl_info"),
                List.of("ptl"),
                List.of("dwd_ptl_info"),
                Instant.now(),
                Map.of("affectedBizDates", List.of(BIZ_DATE), "affectedResources", List.of("dwd_ptl_info")));
    }

    private static void initializeDatabase() {
        try (Connection conn = DriverManager.getConnection(JDBC_URL, "sa", "");
             Statement st = conn.createStatement()) {
            st.execute("CREATE TABLE jx_acl_cache_invalidation_log ("
                    + "id BIGINT NOT NULL AUTO_INCREMENT, "
                    + "event_id VARCHAR(128), "
                    + "event_type VARCHAR(64), "
                    + "namespace VARCHAR(128), "
                    + "invalidation_level VARCHAR(16), "
                    + "affected_tables TEXT, "
                    + "affected_dates TEXT, "
                    + "model_refs TEXT, "
                    + "tags TEXT, "
                    + "evicted_count BIGINT NOT NULL DEFAULT 0, "
                    + "forced_epoch BIGINT, "
                    + "reason VARCHAR(512), "
                    + "created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, "
                    + "PRIMARY KEY (id))");
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to initialize domain event bridge test database", ex);
        }
    }
}
