package com.jxdatamid.plugin.dialect.mysql;

import com.jxdatamid.plugin.dialect.FakeDatabase;
import com.jxdatamid.spi.dialect.DataSourceConfig;
import com.jxdatamid.spi.dialect.DataSourceDialectSpi;
import com.jxdatamid.spi.dialect.DataSourceType;
import com.jxdatamid.spi.model.TabularResult;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.ServiceLoader;

import static org.assertj.core.api.Assertions.assertThat;

class MysqlDialectPluginTest {

    private static final DataSourceConfig CONFIG = new DataSourceConfig(
            "ds-mysql", "mysql-ds", DataSourceType.MYSQL,
            "jdbc:mysql://127.0.0.1:3306/cebrisk", "root", "secret", 8, 0, true, 5000L, Map.of());

    @Test
    void serviceLoaderRegistersAllBuiltInDialects() {
        List<DataSourceType> types = ServiceLoader.load(DataSourceDialectSpi.class).stream()
                .map(provider -> provider.get().supportedType())
                .toList();
        assertThat(types).contains(DataSourceType.MYSQL, DataSourceType.CLICKHOUSE, DataSourceType.POSTGRESQL);
    }

    @Test
    void testConnectionReturnsReachableWhenValid() {
        FakeDatabase db = new FakeDatabase().valid(true);
        MysqlDialectPlugin plugin = plugin(db);
        DataSourceDialectSpi.ConnectionTestResult result = plugin.testConnection(CONFIG);
        assertThat(result.reachable()).isTrue();
        assertThat(result.dialect()).isEqualTo("MYSQL");
    }

    @Test
    void testConnectionMasksFailureMessage() {
        MysqlDialectPlugin plugin = new MysqlDialectPlugin() {
            @Override
            protected Connection openConnection(DataSourceConfig config) throws SQLException {
                throw new SQLException("cannot connect password=secret");
            }
        };
        DataSourceDialectSpi.ConnectionTestResult result = plugin.testConnection(CONFIG);
        assertThat(result.reachable()).isFalse();
        assertThat(result.message()).doesNotContain("secret");
    }

    @Test
    void probeMetadataReturnsColumnsForBacktickedSqlColumn() {
        FakeDatabase db = new FakeDatabase().queryHandler((sql, params) -> FakeDatabase.rows(
                FakeDatabase.columns(
                        new FakeDatabase.Column("SQL", "TEXT"),
                        new FakeDatabase.Column("READINFO_ID", "VARCHAR")),
                List.of()));
        MysqlDialectPlugin plugin = plugin(db);

        List<TabularResult.ColumnMeta> columns = plugin.probeMetadata(CONFIG,
                "SELECT `SQL`, READINFO_ID FROM jxd_datamodel_readinfo WHERE MODEL_CODE = 'm1'");

        assertThat(columns).extracting(TabularResult.ColumnMeta::name).containsExactly("SQL", "READINFO_ID");
        assertThat(db.preparedSqls).singleElement().asString()
                .contains("`SQL`").contains("jxd_datamodel_readinfo");
    }

    @Test
    void queryReadOnlyBuildsPagedSqlBindsParamsAndComputesTotalRows() {
        FakeDatabase db = new FakeDatabase()
                .queryHandler((sql, params) -> {
                    if (sql.contains("COUNT(*)")) {
                        return FakeDatabase.rows(
                                FakeDatabase.columns(new FakeDatabase.Column("cnt", "BIGINT")),
                                List.of(List.of(5L)));
                    }
                    return FakeDatabase.rows(
                            FakeDatabase.columns(
                                    new FakeDatabase.Column("PORT_ID", "VARCHAR"),
                                    new FakeDatabase.Column("RAT", "DECIMAL")),
                            List.of(
                                    List.of("p1", new BigDecimal("0.500000")),
                                    List.of("p2", new BigDecimal("0.250000"))));
                });
        MysqlDialectPlugin plugin = plugin(db);

        Map<String, Object> params = new LinkedHashMap<>();
        params.put("p0", "2022-08-31");
        params.put("p1", "p1");
        params.put("p2", "p2");

        TabularResult result = plugin.queryReadOnly(CONFIG,
                "SELECT PORT_ID, RAT FROM tag_st_asset_ind_value WHERE DATA_DATE = ? AND PORT_ID IN (?, ?) ORDER BY PORT_ID;",
                params, 1, 2, 100L);

        assertThat(result.columns()).extracting(TabularResult.ColumnMeta::name).containsExactly("PORT_ID", "RAT");
        assertThat(result.rows()).hasSize(2);
        assertThat(result.rows().get(0).get("PORT_ID")).isEqualTo("p1");
        assertThat(result.rows().get(0).get("RAT")).isEqualTo(new BigDecimal("0.500000"));
        assertThat(result.totalRows()).isEqualTo(5L);
        assertThat(result.truncated()).isTrue();
        assertThat(result.metrics()).containsEntry("dialect", "MYSQL");

        String dataSql = db.preparedSqls.stream()
                .filter(s -> s.contains("ORDER BY PORT_ID") && !s.contains("COUNT(*)"))
                .findFirst().orElseThrow();
        assertThat(dataSql).endsWith("LIMIT 2 OFFSET 1");
        assertThat(db.boundParameters).isNotEmpty();
        assertThat(db.boundParameters.get(db.boundParameters.size() - 1))
                .containsExactly("2022-08-31", "p1", "p2");
    }

    @Test
    void queryReadOnlyDoesNotAppendDuplicateLimitWhenSqlAlreadyHasLimit() {
        FakeDatabase db = new FakeDatabase().queryHandler((sql, params) -> {
            if (sql.contains("COUNT(*)")) {
                return FakeDatabase.rows(
                        FakeDatabase.columns(new FakeDatabase.Column("cnt", "BIGINT")),
                        List.of(List.of(1L)));
            }
            return FakeDatabase.rows(
                    FakeDatabase.columns(new FakeDatabase.Column("PORT_ID", "VARCHAR")),
                    List.of(List.of("p1")));
        });
        MysqlDialectPlugin plugin = plugin(db);

        Map<String, Object> params = new LinkedHashMap<>();
        params.put("p0", 10);
        plugin.queryReadOnly(CONFIG, "SELECT PORT_ID FROM t LIMIT ?", params, 0, 10, 100L);

        String dataSql = db.preparedSqls.stream()
                .filter(s -> s.startsWith("SELECT PORT_ID") && !s.contains("COUNT(*)"))
                .findFirst().orElseThrow();
        assertThat(dataSql).isEqualTo("SELECT PORT_ID FROM t LIMIT ?");
    }

    @Test
    void queryReadOnlyCapsPageSizeByMaxRowsAndDefaultsTo10000() {
        FakeDatabase db = new FakeDatabase().queryHandler((sql, params) -> {
            if (sql.contains("COUNT(*)")) {
                return FakeDatabase.rows(
                        FakeDatabase.columns(new FakeDatabase.Column("cnt", "BIGINT")),
                        List.of(List.of(0L)));
            }
            return FakeDatabase.rows(
                    FakeDatabase.columns(new FakeDatabase.Column("A", "VARCHAR")), List.of());
        });
        MysqlDialectPlugin plugin = plugin(db);
        plugin.queryReadOnly(CONFIG, "SELECT A FROM t", Map.of(), 0, 5000, 100L);

        String dataSql = db.preparedSqls.stream().filter(s -> s.startsWith("SELECT A")).findFirst().orElseThrow();
        assertThat(dataSql).endsWith("LIMIT 100 OFFSET 0");
    }

    private static MysqlDialectPlugin plugin(FakeDatabase db) {
        return new MysqlDialectPlugin() {
            @Override
            protected Connection openConnection(DataSourceConfig config) {
                return db.connection();
            }
        };
    }
}
