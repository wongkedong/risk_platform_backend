package com.jxdatamid.plugin.dialect.clickhouse;

import com.jxdatamid.plugin.dialect.FakeDatabase;
import com.jxdatamid.spi.dialect.DataSourceConfig;
import com.jxdatamid.spi.dialect.DataSourceDialectSpi;
import com.jxdatamid.spi.dialect.DataSourceType;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ClickHouseDialectPluginTest {

    private static final DataSourceConfig CONFIG = new DataSourceConfig(
            "ds-ck", "clickhouse-ds", DataSourceType.CLICKHOUSE,
            "jdbc:clickhouse://127.0.0.1:8123/default", "default", "", 8, 0, false, 5000L, Map.of());

    private static DataSourceDialectSpi.BatchWritePlan plan(DataSourceDialectSpi.BatchWritePlan.WriteOperation operation) {
        if (operation == DataSourceDialectSpi.BatchWritePlan.WriteOperation.DELETE) {
            return new DataSourceDialectSpi.BatchWritePlan(
                    "dwd_ast_info",
                    List.of("SEC_ID", "VDATE"),
                    List.of("SEC_ID", "VDATE"),
                    List.of(
                            Map.of("SEC_ID", "000001.SZ", "VDATE", "2024-01-02"),
                            Map.of("SEC_ID", "000002.SZ", "VDATE", "2024-01-02")),
                    operation,
                    100,
                    true);
        }
        return new DataSourceDialectSpi.BatchWritePlan(
                "dwd_ast_info",
                List.of("SEC_ID", "VDATE"),
                List.of("SEC_ID", "VDATE", "RAT"),
                List.of(
                        Map.of("SEC_ID", "000001.SZ", "VDATE", "2024-01-02", "RAT", 0.5),
                        Map.of("SEC_ID", "000001.SZ", "VDATE", "2024-01-03", "RAT", 0.6)),
                operation,
                100,
                true);
    }

    private static FakeDatabase db(String engineFull, String partitionKey) {
        return new FakeDatabase().queryHandler((sql, params) -> {
            if (sql.contains("system.tables")) {
                return FakeDatabase.rows(
                        FakeDatabase.columns(
                                new FakeDatabase.Column("engine_full", "String"),
                                new FakeDatabase.Column("partition_key", "String")),
                        List.of(List.of(engineFull, partitionKey)));
            }
            if (sql.contains("system.columns")) {
                return FakeDatabase.rows(
                        FakeDatabase.columns(new FakeDatabase.Column("name", "String")),
                        List.of(
                                List.of("SEC_ID"),
                                List.of("VDATE"),
                                List.of("RAT"),
                                List.of("_sign")));
            }
            if (sql.contains("system.parts")) {
                return FakeDatabase.rows(
                        FakeDatabase.columns(new FakeDatabase.Column("partition", "String")),
                        List.of(List.of("202401")));
            }
            if (sql.contains("count()")) {
                return FakeDatabase.rows(
                        FakeDatabase.columns(new FakeDatabase.Column("count()", "UInt64")),
                        List.of(List.of(1L)));
            }
            return FakeDatabase.rows(
                    FakeDatabase.columns(new FakeDatabase.Column("col", "String")), List.of());
        });
    }

    private static ClickHouseDialectPlugin plugin(FakeDatabase db) {
        return new ClickHouseDialectPlugin() {
            @Override
            protected Connection openConnection(DataSourceConfig config) {
                return db.connection();
            }
        };
    }

    @Test
    void updateOnNoPartitionCollapsingMergeTreeUsesTempTableSignMinusOneOptimizeAndCleanup() {
        FakeDatabase db = db("CollapsingMergeTree(_sign) ORDER BY (START_DATE, SEC_ID)", "");
        ClickHouseDialectPlugin plugin = plugin(db);

        DataSourceDialectSpi.BatchWriteResult result = plugin.batchWrite(CONFIG, plan(DataSourceDialectSpi.BatchWritePlan.WriteOperation.UPDATE));

        assertThat(result.committed()).isTrue();
        assertThat(result.insertedRows()).isEqualTo(2L);
        assertThat(result.updatedRows()).isEqualTo(1L);
        assertThat(result.affectedRows()).isEqualTo(3L);

        String createSql = db.executedStatements.stream()
                .filter(s -> s.startsWith("CREATE TABLE dwd_ast_info_tmp_"))
                .findFirst().orElseThrow();
        assertThat(createSql).endsWith(" AS dwd_ast_info");
        String tmpTable = createSql.split("\\s+")[2];

        assertThat(db.preparedSqls).anyMatch(s -> s.startsWith("INSERT INTO " + tmpTable + " (SEC_ID, VDATE, RAT, _sign)"));
        assertThat(db.executedBatches).hasSize(2);
        assertThat(db.executedBatches.get(0)).hasSize(4);
        assertThat(db.executedBatches.get(0).get(3)).isEqualTo(1);

        String cancelSql = db.executedStatements.stream()
                .filter(s -> s.startsWith("INSERT INTO dwd_ast_info (SEC_ID, VDATE, RAT, _sign) SELECT"))
                .findFirst().orElseThrow();
        assertThat(cancelSql).contains("SELECT SEC_ID, VDATE, RAT, -1 FROM dwd_ast_info");
        assertThat(cancelSql).contains("_sign = 1");
        assertThat(cancelSql).contains("(SEC_ID, VDATE) IN (SELECT DISTINCT SEC_ID, VDATE FROM " + tmpTable + ")");

        assertThat(db.executedStatements).contains("INSERT INTO dwd_ast_info SELECT * FROM " + tmpTable);
        assertThat(db.executedStatements).contains("OPTIMIZE TABLE dwd_ast_info FINAL");
        assertThat(db.executedStatements).noneMatch(s -> s.contains("OPTIMIZE TABLE dwd_ast_info PARTITION"));
        assertThat(db.executedStatements).contains("DROP TABLE IF EXISTS " + tmpTable);
        assertThat(db.executedStatements.get(db.executedStatements.size() - 1))
                .isEqualTo("DROP TABLE IF EXISTS " + tmpTable);
    }

    @Test
    void deleteOnNoPartitionCollapsingMergeTreeCancelsOldRowsAndDoesNotInsertNewRows() {
        FakeDatabase db = db("CollapsingMergeTree(_sign) ORDER BY (START_DATE, SEC_ID)", "");
        ClickHouseDialectPlugin plugin = plugin(db);

        DataSourceDialectSpi.BatchWriteResult result = plugin.batchWrite(CONFIG, plan(DataSourceDialectSpi.BatchWritePlan.WriteOperation.DELETE));

        assertThat(result.committed()).isTrue();
        assertThat(result.deletedRows()).isEqualTo(1L);
        assertThat(result.insertedRows()).isZero();
        String tmpTable = db.executedStatements.stream()
                .filter(s -> s.startsWith("CREATE TABLE dwd_ast_info_tmp_"))
                .map(s -> s.split("\\s+")[2])
                .findFirst().orElseThrow();

        assertThat(db.executedStatements).anyMatch(s -> s.startsWith("INSERT INTO dwd_ast_info (SEC_ID, VDATE, RAT, _sign) SELECT"));
        assertThat(db.executedStatements)
                .noneMatch(s -> s.equals("INSERT INTO dwd_ast_info SELECT * FROM " + tmpTable));
        assertThat(db.executedStatements).contains("OPTIMIZE TABLE dwd_ast_info FINAL");
        assertThat(db.executedStatements).contains("DROP TABLE IF EXISTS " + tmpTable);
    }

    @Test
    void optimizeUsesAffectedPartitionsWhenPartitionKeyExists() {
        FakeDatabase db = db("CollapsingMergeTree(_sign) ORDER BY (START_DATE, SEC_ID)", "toYYYYMM(VDATE)");
        ClickHouseDialectPlugin plugin = plugin(db);

        DataSourceDialectSpi.BatchWriteResult result = plugin.batchWrite(CONFIG, plan(DataSourceDialectSpi.BatchWritePlan.WriteOperation.DELETE));

        assertThat(result.committed()).isTrue();
        assertThat(db.preparedSqls).anyMatch(s -> s.contains("system.parts"));
        assertThat(db.executedStatements).contains("OPTIMIZE TABLE dwd_ast_info PARTITION '202401' FINAL");
        assertThat(db.executedStatements).doesNotContain("OPTIMIZE TABLE dwd_ast_info FINAL");
    }

    @Test
    void tempTableIsDroppedInFinallyWhenMainFlowFails() {
        FakeDatabase db = db("CollapsingMergeTree(_sign) ORDER BY (START_DATE, SEC_ID)", "")
                .failingSql(sql -> sql.startsWith("INSERT INTO dwd_ast_info SELECT * FROM"));
        ClickHouseDialectPlugin plugin = plugin(db);

        DataSourceDialectSpi.BatchWriteResult result = plugin.batchWrite(CONFIG, plan(DataSourceDialectSpi.BatchWritePlan.WriteOperation.UPDATE));

        assertThat(result.committed()).isFalse();
        String tmpTable = db.executedStatements.stream()
                .filter(s -> s.startsWith("CREATE TABLE dwd_ast_info_tmp_"))
                .map(s -> s.split("\\s+")[2])
                .findFirst().orElseThrow();
        assertThat(db.executedStatements).contains("DROP TABLE IF EXISTS " + tmpTable);
        assertThat(db.executedStatements.get(db.executedStatements.size() - 1))
                .isEqualTo("DROP TABLE IF EXISTS " + tmpTable);
    }

    @Test
    void clusterOptionsAddOnClusterAndSystemSyncReplicaForReplicatedEngine() {
        FakeDatabase db = db("ReplicatedCollapsingMergeTree(_sign) ORDER BY (START_DATE, SEC_ID)", "");
        DataSourceConfig clusterConfig = new DataSourceConfig(
                "ds-ck-cluster", "clickhouse-cluster", DataSourceType.CLICKHOUSE,
                "jdbc:clickhouse://127.0.0.1:8123/default", "default", "", 8, 0, false, 5000L,
                Map.of("clusterEnabled", "true", "clusterName", "cluster_a"));
        ClickHouseDialectPlugin plugin = plugin(db);

        DataSourceDialectSpi.BatchWriteResult result = plugin.batchWrite(clusterConfig, plan(DataSourceDialectSpi.BatchWritePlan.WriteOperation.UPDATE));

        assertThat(result.committed()).isTrue();
        assertThat(db.executedStatements).anyMatch(s -> s.startsWith("CREATE TABLE dwd_ast_info_tmp_") && s.contains(" ON CLUSTER cluster_a AS dwd_ast_info"));
        assertThat(db.executedStatements).contains("SYSTEM SYNC REPLICA dwd_ast_info");
        assertThat(db.executedStatements).anyMatch(s -> s.startsWith("DROP TABLE IF EXISTS dwd_ast_info_tmp_") && s.endsWith(" ON CLUSTER cluster_a"));
    }

    @Test
    void directInsertUsesSinglePreparedBatchWithoutTempTable() {
        FakeDatabase db = db("CollapsingMergeTree(_sign) ORDER BY (START_DATE, SEC_ID)", "");
        ClickHouseDialectPlugin plugin = plugin(db);

        DataSourceDialectSpi.BatchWriteResult result = plugin.batchWrite(CONFIG, plan(DataSourceDialectSpi.BatchWritePlan.WriteOperation.INSERT));

        assertThat(result.committed()).isTrue();
        assertThat(result.insertedRows()).isEqualTo(2L);
        assertThat(db.executedStatements).noneMatch(s -> s.startsWith("CREATE TABLE"));
        assertThat(db.preparedSqls).contains("INSERT INTO dwd_ast_info (SEC_ID, VDATE, RAT) VALUES (?, ?, ?)");
        assertThat(db.executedBatches).hasSize(2);
    }

    @Test
    void testConnectionFailsGracefullyOnSqlException() {
        ClickHouseDialectPlugin plugin = new ClickHouseDialectPlugin() {
            @Override
            protected Connection openConnection(DataSourceConfig config) throws SQLException {
                throw new SQLException("refused");
            }
        };
        DataSourceDialectSpi.ConnectionTestResult result = plugin.testConnection(CONFIG);
        assertThat(result.reachable()).isFalse();
        assertThat(result.message()).contains("refused");
    }
}
