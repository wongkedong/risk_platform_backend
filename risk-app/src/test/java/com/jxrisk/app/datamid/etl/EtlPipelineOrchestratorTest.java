package com.jxrisk.app.datamid.etl;

import com.jxdatamid.plugin.etl.sample.ClickHouseIdempotentWriterPlugin;
import com.jxdatamid.plugin.etl.sample.DwdAstInfoProcessorPlugin;
import com.jxdatamid.plugin.etl.sample.JdbcChunkReaderPlugin;
import com.jxdatamid.spi.etl.EtlWriterSpi;
import com.jxdatamid.spi.infra.CacheEnvelope;
import com.jxdatamid.spi.model.DataRecord;
import com.jxdatamid.spi.model.ExecutionContext;
import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.app.platform.cache.CacheInvalidationService;
import com.jxrisk.app.platform.cache.CacheKeyBuilder;
import com.jxrisk.app.platform.cache.CaffeineResultCache;
import com.jxrisk.ext.api.DomainEvent;
import com.jxrisk.ext.api.ErrorCode;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EtlPipelineOrchestratorTest {

    private static final String TABLE = "dwd_ast_info";
    private static final String BIZ_DATE = "2026-12-29";

    private JdbcDataSource sourceDataSource;
    private CaffeineResultCache cache;
    private CacheInvalidationService invalidationService;
    private JdbcChunkReaderPlugin reader;
    private DwdAstInfoProcessorPlugin processor;
    private ClickHouseIdempotentWriterPlugin writer;
    private EtlPipelineOrchestrator orchestrator;

    @BeforeEach
    void setUp() throws Exception {
        sourceDataSource = new JdbcDataSource();
        sourceDataSource.setURL("jdbc:h2:mem:etl_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1");
        sourceDataSource.setUser("sa");
        sourceDataSource.setPassword("");
        seedSourceTable();

        cache = new CaffeineResultCache();
        invalidationService = new CacheInvalidationService(cache);
        reader = new JdbcChunkReaderPlugin();
        processor = new DwdAstInfoProcessorPlugin();
        writer = new ClickHouseIdempotentWriterPlugin();
        orchestrator = new EtlPipelineOrchestrator(invalidationService);
    }

    private void seedSourceTable() throws Exception {
        try (Connection conn = sourceDataSource.getConnection(); Statement st = conn.createStatement()) {
            st.execute("CREATE TABLE src_ast_info ("
                    + "SEC_ID VARCHAR(32), VDATE DATE, SEC_NAME VARCHAR(100), "
                    + "COUPON_SPECIES VARCHAR(32), STOCK_INVEST_NATURE VARCHAR(32), "
                    + "CHENG_TOU_LEVEL VARCHAR(32), CHENG_TOU_FLAG VARCHAR(32), IS_MODIFY VARCHAR(4))");
            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO src_ast_info (SEC_ID, VDATE, SEC_NAME, COUPON_SPECIES, "
                            + "STOCK_INVEST_NATURE, CHENG_TOU_LEVEL, CHENG_TOU_FLAG, IS_MODIFY) "
                            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)")) {
                insertSource(ps, "S1", "2026-12-29", "债券一", "国债", "股权", "1级", "Y", null);
                insertSource(ps, "S2", "2026-12-29", "债券二", "金融债", "债权", "2级", "N", null);
                insertSource(ps, "S3", "2026-12-28", "债券三", "企业债", "其他", "3级", "N", null);
            }
        }
    }

    private static void insertSource(PreparedStatement ps,
                                     String secId,
                                     String vdate,
                                     String secName,
                                     String couponAlias,
                                     String stockNatureAlias,
                                     String chengTouLevelAlias,
                                     String chengTouFlag,
                                     String isModify) throws Exception {
        ps.setString(1, secId);
        ps.setDate(2, Date.valueOf(vdate));
        ps.setString(3, secName);
        ps.setString(4, couponAlias);
        ps.setString(5, stockNatureAlias);
        ps.setString(6, chengTouLevelAlias);
        ps.setString(7, chengTouFlag);
        ps.setString(8, isModify);
        ps.executeUpdate();
    }

    @Test
    void sampleAPipelineIsIdempotentFillsDefaultsAndPublishesL1Invalidation() {
        assertThat(DwdAstInfoProcessorPlugin.columnCount()).isEqualTo(171);
        assertThat(DwdAstInfoProcessorPlugin.targetColumns()).contains(
                "OUPON_SPECIES", "STOCT_INVEST_NATURE", "CHENG_TOU_ELVEL", "CHENG_TOU_FALG");
        assertThat(DwdAstInfoProcessorPlugin.nonNullableDefaults())
                .containsKeys("COL_RATE", "REPO_INITIAL_DATE", "REPO_DUE_DATE");

        String cacheKey = putCacheEnvelope();
        List<String> checkpointOffsets = new ArrayList<>();

        EtlPipelineOrchestrator.EtlPipelineRequest request = EtlPipelineOrchestrator.EtlPipelineRequest.builder()
                .taskId("sample-a-task-1")
                .reader(reader)
                .processor(processor)
                .writer(writer)
                .sourceRef("src_ast_info")
                .targetTable(TABLE)
                .targetRef(TABLE)
                .context(context())
                .chunkSize(2)
                .readerOptions(Map.of("dataSource", sourceDataSource))
                .writerOptions(Map.of())
                .checkpointCallback((taskId, offset, processed) -> checkpointOffsets.add(taskId + "@" + offset))
                .build();

        EtlPipelineOrchestrator.EtlRunResult firstRun = orchestrator.execute(request);

        assertThat(firstRun.readCount()).isEqualTo(3);
        assertThat(firstRun.filteredCount()).isZero();
        assertThat(firstRun.tmpRowCount()).isEqualTo(3);
        assertThat(firstRun.writtenRows()).isEqualTo(3);
        assertThat(firstRun.committed()).isTrue();
        assertThat(firstRun.chunks()).isEqualTo(2);
        assertThat(firstRun.checkpointOffsets()).containsExactly(2L, 3L);
        assertThat(checkpointOffsets).containsExactly("sample-a-task-1@2", "sample-a-task-1@3");
        assertThat(writer.tmpRowCount(TABLE)).isZero();
        assertThat(writer.targetRowCount(TABLE)).isEqualTo(3);
        assertThat(firstRun.targetTable()).isEqualTo(TABLE);

        assertThat(firstRun.event().eventType()).isEqualTo(DomainEvent.EVENT_ETL_PLUGIN_LOAD);
        assertThat(firstRun.event().state()).isEqualTo(DomainEvent.STATE_SUCCEEDED);
        assertThat(firstRun.event().affectedTables()).containsExactly(TABLE);
        assertThat(firstRun.event().bizDate()).isEqualTo(BIZ_DATE);
        assertThat(firstRun.cacheInvalidation()).isNotNull();
        assertThat(firstRun.cacheInvalidation().level()).isEqualTo("L1");
        assertThat(firstRun.cacheInvalidation().evictedCount()).isEqualTo(1L);
        assertThat(firstRun.cacheInvalidation().affectedTables()).contains(TABLE);
        assertThat(firstRun.cacheInvalidation().bizDates()).contains(BIZ_DATE);
        assertThat(cache.get(cacheKey)).isEmpty();

        List<Map<String, Object>> rowsAfterFirst = copyRows(writer.rowsFor(TABLE));
        assertThat(rowsAfterFirst).hasSize(3);
        for (Map<String, Object> row : rowsAfterFirst) {
            assertThat(row).hasSize(171);
            assertThat(row.keySet()).containsExactlyElementsOf(DwdAstInfoProcessorPlugin.targetColumns());
            assertThat(row.get("COL_RATE")).isEqualTo(BigDecimal.ZERO);
            assertThat(row.get("START_DATE")).isEqualTo(LocalDate.of(1970, 1, 1));
            assertThat(row.get("END_DATE")).isEqualTo(LocalDate.of(1970, 1, 1));
            assertThat(row.get("REPO_INITIAL_DATE")).isEqualTo(LocalDate.of(1970, 1, 1));
            assertThat(row.get("REPO_DUE_DATE")).isEqualTo(LocalDate.of(1970, 1, 1));
            assertThat(row.get("CREATE_USER")).isEqualTo("");
            assertThat(row.get("UPDATE_USER")).isEqualTo("");
            assertThat(row.get("CREATE_TIME")).isEqualTo(LocalDateTime.of(1970, 1, 1, 0, 0));
            assertThat(row.get("_sign")).isEqualTo(1);
        }
        Map<String, Object> s1 = rowsAfterFirst.stream()
                .filter(row -> "S1".equals(row.get("SEC_ID"))).findFirst().orElseThrow();
        assertThat(s1.get("OUPON_SPECIES")).isEqualTo("国债");
        assertThat(s1.get("STOCT_INVEST_NATURE")).isEqualTo("股权");
        assertThat(s1.get("CHENG_TOU_ELVEL")).isEqualTo("1级");
        assertThat(s1.get("CHENG_TOU_FALG")).isEqualTo("Y");

        putCacheEnvelope();
        EtlPipelineOrchestrator.EtlRunResult secondRun = orchestrator.execute(request);
        assertThat(secondRun.tmpRowCount()).isEqualTo(3);
        assertThat(secondRun.cacheInvalidation().level()).isEqualTo("L1");
        assertThat(secondRun.cacheInvalidation().evictedCount()).isEqualTo(1L);
        assertThat(writer.targetRowCount(TABLE)).isEqualTo(3);
        assertThat(copyRows(writer.rowsFor(TABLE))).isEqualTo(rowsAfterFirst);
        assertThat(invalidationService.history()).hasSize(2);
        assertThat(invalidationService.history()).allMatch(record -> "L1".equals(record.level()));
    }

    @Test
    void rowCountMismatchRollsBackAndFailsWith30002() throws Exception {
        String cacheKey = putCacheEnvelope();
        EtlWriterSpi losingWriter = new EtlWriterSpi() {
            @Override
            public String writerId() {
                return "losing-writer";
            }

            @Override
            public WriteResult writeChunk(WriteChunk chunk) {
                long written = Math.max(0, chunk.records().size() - 1);
                return new WriteResult(written, 0L, true, "dropped one row");
            }
        };
        EtlPipelineOrchestrator.EtlPipelineRequest request = EtlPipelineOrchestrator.EtlPipelineRequest.builder()
                .taskId("sample-a-mismatch")
                .reader(reader)
                .processor(processor)
                .writer(losingWriter)
                .sourceRef("src_ast_info")
                .targetTable(TABLE)
                .context(context())
                .chunkSize(10)
                .readerOptions(Map.of("dataSource", sourceDataSource))
                .build();

        assertThatThrownBy(() -> orchestrator.execute(request))
                .isInstanceOf(PlatformException.class)
                .satisfies(ex -> assertThat(((PlatformException) ex).errorCode())
                        .isEqualTo(ErrorCode.ETL_ROW_COUNT_MISMATCH))
                .hasMessageContaining("30002")
                .hasMessageContaining("行数");
        assertThat(cache.get(cacheKey)).isPresent();
        assertThat(invalidationService.history()).isEmpty();
        assertThat(writer.targetRowCount(TABLE)).isZero();
    }

    @Test
    void writerSkipsUpdateForExistingRowWithIsModifyN() {
        ClickHouseIdempotentWriterPlugin directWriter = new ClickHouseIdempotentWriterPlugin();
        directWriter.writeChunk(new EtlWriterSpi.WriteChunk(TABLE, List.of(
                new DataRecord(0L, Map.of("SEC_ID", "K1", "VDATE", "2026-12-29",
                        "IS_MODIFY", "N", "SEC_NAME", "original"))), Map.of()));
        assertThat(directWriter.commitTarget(TABLE)).isEqualTo(1);

        directWriter.writeChunk(new EtlWriterSpi.WriteChunk(TABLE, List.of(
                new DataRecord(0L, Map.of("SEC_ID", "K1", "VDATE", "2026-12-29",
                        "IS_MODIFY", "N", "SEC_NAME", "should-not-overwrite"))), Map.of()));
        assertThat(directWriter.commitTarget(TABLE)).isEqualTo(1);
        assertThat(directWriter.rowsFor(TABLE).get(0).get("SEC_NAME")).isEqualTo("original");
    }

    @Test
    void processorOnlyMapsExplicitHistoricalWhitelistAliases() {
        Map<String, Object> row = DwdAstInfoProcessorPlugin.normalizeValues(Map.of(
                "SEC_ID", "X",
                "COUPON_SPECIES", "国债",
                "CHENG_TOU_LEVEL", "1级",
                "UNKNOWN_MISSPELLED_COLUMN", "ignored"));
        assertThat(row).hasSize(171);
        assertThat(row.get("OUPON_SPECIES")).isEqualTo("国债");
        assertThat(row.get("CHENG_TOU_ELVEL")).isEqualTo("1级");
        assertThat(row).doesNotContainKey("UNKNOWN_MISSPELLED_COLUMN");
        assertThat(DwdAstInfoProcessorPlugin.historicalSpellingWhitelist())
                .containsExactlyInAnyOrder("OUPON_SPECIES", "STOCT_INVEST_NATURE",
                        "CHENG_TOU_ELVEL", "CHENG_TOU_FALG");
    }

    private static ExecutionContext context() {
        return ExecutionContext.builder()
                .executionId("exec-1")
                .traceId("trace-1")
                .tenantId("tenant1")
                .bizDate(LocalDate.parse(BIZ_DATE))
                .batchNo("batch-1")
                .operatorId("tester")
                .build();
    }

    private String putCacheEnvelope() {
        Map<String, Object> params = Map.of("table", TABLE);
        String key = CacheKeyBuilder.build("tenant1", "master", "asset", "list", BIZ_DATE, "p1", params);
        CacheEnvelope envelope = new CacheEnvelope(
                key, "tenant1", "v1", "tenant1", "master", "asset", "list", BIZ_DATE, "p1",
                List.of(BIZ_DATE), List.of(TABLE), List.of(TABLE),
                CacheKeyBuilder.paramDigest(params), Instant.now(), 120, "1",
                cache.currentEpoch("tenant1"), "cached-row");
        cache.put(envelope);
        return key;
    }

    private static List<Map<String, Object>> copyRows(List<Map<String, Object>> rows) {
        List<Map<String, Object>> copy = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            copy.add(new java.util.LinkedHashMap<>(row));
        }
        return copy;
    }
}
