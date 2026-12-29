package com.jxrisk.app.features.masterdata.config;

import com.jxdatamid.plugin.dialect.clickhouse.ClickHouseCollapseWriter;
import com.jxdatamid.spi.dialect.DataSourceDialectSpi;
import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.app.platform.config.PlatformDataSource;
import com.jxrisk.ext.api.ErrorCode;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Repository for base configuration data. MySQL owns {@code benchmark_scheme},
 * {@code benchmark_effective_date}, {@code benchmark_config} and
 * {@code invest_pool_list_log}; ClickHouse owns the market benchmark/index/rate,
 * risk-free-rate, invest-pool and portfolio-group tables. Writes to ClickHouse always go
 * through {@link ClickHouseCollapseWriter} against the explicitly injected ClickHouse
 * data source.
 */
@Repository
public class BenchmarkRepository {

    private static final List<String> BENCHMARK_COLUMNS = List.of(
            "BENCHMARK_ID", "BENCHMARK_NAME", "BENCHMARK_TYPE", "INPUT_TYPE", "PUB_DATE",
            "INCOME_TYPE", "BENCHMARK_DATE", "BENCHMARK_POINTS", "CREATE_USER", "CREATE_TIME",
            "UPDATE_USER", "UPDATE_TIME");
    private static final List<String> BENCHMARK_DET_COLUMNS = List.of(
            "BENCHMARK_ID", "VALID_DATE", "INVALID_DATE", "B_E_TYPE", "WEIGHT", "B_ELEMENT_Z",
            "B_ELEMENT_G", "INPUT_TYPE", "SEC_NO", "BASICDATA_TYPE", "K_POINT", "INT_CURVE_TYPE",
            "CREATE_USER", "CREATE_TIME", "UPDATE_USER", "UPDATE_TIME");
    private static final List<String> BENCHMARK_QUOTE_COLUMNS = List.of(
            "BENCHMARK_ID", "VALID_DATE", "S_DQ_CLOSE", "S_DQ_PCTCHANGE", "INPUT_TYPE",
            "CREATE_USER", "CREATE_TIME", "UPDATE_USER", "UPDATE_TIME");
    private static final List<String> INDEX_COLUMNS = List.of(
            "INDEX_CODE", "INDEX_NAME", "EFFECTFLAG", "REMARK", "CCY", "CUSTOM_INDEX_TYPE",
            "INDEX_KIND", "BENCHMARK_DATE", "BENCHMARK_POINTS", "WEIGHTING_PATTERN");
    private static final List<String> INDEX_MEMBER_COLUMNS = List.of(
            "SEQ_NO", "INDEX_CODE", "VALID_DATE", "INVALID_DATE", "CFQDM", "CFQMC", "WEIGHT",
            "INPUT_TYPE", "CFQTYPE");
    private static final List<String> INDEX_QUOTE_COLUMNS = List.of(
            "INDEX_CODE", "VALID_DATE", "INVALID_DATE", "CRNCY_CODE", "S_DQ_OPEN", "S_DQ_HIGH",
            "S_DQ_LOW", "S_DQ_CLOSE", "S_DQ_CHANGE", "S_DQ_PCTCHANGE");
    private static final List<String> RATE_COLUMNS = List.of(
            "INT_RATE_ID", "INT_RATE_NAME", "CCY", "EFFECTFLAG", "REMARK", "INT_RATE_TYPE",
            "PUB_DATE", "REPO_DAYS_START", "REPO_DAYS_END");
    private static final List<String> RISK_FREE_RATE_COLUMNS = List.of(
            "SEC_NQ", "PORT_ID", "INT_RATE_ID", "IS_CURRENCY", "INPUT_TYPE",
            "CREATE_USER", "CREATE_TIME", "UPDATE_USER", "UPDATE_TIME");
    private static final List<String> INVEST_POOL_COLUMNS = List.of(
            "GROUP_ID", "OP_DATE", "SEC_NAME", "SEC_ID", "INPUT_TYPE", "OPERATE_PS",
            "VALID_DATE", "INVALID_DATE", "CREATE_USER", "CREATE_TIME", "UPDATE_USER", "UPDATE_TIME");
    private static final List<String> PTL_GROUP_COLUMNS = List.of(
            "GROUP_ID", "GROUP_NAME", "INPUT_TYPE", "LIST_PROPERTIES", "I_P_TYPE", "VALID_DATE",
            "CLASSIFY", "CREATE_USER", "CREATE_TIME", "UPDATE_USER", "UPDATE_TIME");
    private static final List<String> PTL_GROUP_FUND_COLUMNS = List.of(
            "GROUP_ID", "SEC_ID", "SEC_NAME", "INPUT_TYPE",
            "NONSTANDARD_LIMIT", "STOCK_LIMIT", "PO_LIMIT", "ENTRUST_LIMIT",
            "SYNC_DATE", "FIRST_ACCESS_DATE", "IS_REGULATORY_REPORTING", "REGULATORY_REPORTING_DATE",
            "IS_DURATION_EVALUATE", "DURATION_EVALUATE_DATE", "FIRST_ACCESS_DEPT", "CATEGORY_LIST",
            "VALID_DATE", "INVALID_DATE", "CREATE_USER", "CREATE_TIME", "UPDATE_USER", "UPDATE_TIME");
    private static final List<String> INVEST_POOL_LOG_COLUMNS = List.of(
            "GROUP_ID", "SEC_ID", "SEC_NAME", "OP_DATE", "OPERATE_PS", "INPUT_TYPE",
            "CREATE_USER", "CREATE_TIME", "UPDATE_USER", "UPDATE_TIME");

    private final JdbcTemplate jdbc;
    private final JdbcTemplate ckJdbc;
    private final ClickHouseCollapseWriter collapseWriter;

    public BenchmarkRepository(PlatformDataSource platformDataSource,
                               @Qualifier("clickHouseJdbcTemplate") JdbcTemplate ckJdbc,
                               @Qualifier("clickHouseCollapseWriter") ClickHouseCollapseWriter collapseWriter) {
        this.jdbc = platformDataSource.jdbcTemplate();
        this.ckJdbc = ckJdbc;
        this.collapseWriter = collapseWriter;
    }

    // ------------------------------------------------------------------ MySQL: benchmark_scheme

    public List<SchemeRow> findSchemes(String keyword) {
        StringBuilder sql = new StringBuilder(
                "SELECT seqno, scheme_name, class_code, effective_date, effect_flag, "
                        + "CREATE_USER, CREATE_TIME, UPDATE_USER, UPDATE_TIME FROM benchmark_scheme");
        List<Object> args = new ArrayList<>();
        if (keyword != null && !keyword.isBlank()) {
            String pattern = "%" + keyword.trim() + "%";
            sql.append(" WHERE (seqno LIKE ? OR scheme_name LIKE ? OR class_code LIKE ?)");
            args.add(pattern);
            args.add(pattern);
            args.add(pattern);
        }
        sql.append(" ORDER BY effective_date DESC, seqno");
        return List.copyOf(jdbc.query(sql.toString(), (rs, rowNum) -> mapScheme(rs), args.toArray()));
    }

    public SchemeRow findScheme(String seqno) {
        if (seqno == null || seqno.isBlank()) {
            return null;
        }
        List<SchemeRow> rows = jdbc.query(
                "SELECT seqno, scheme_name, class_code, effective_date, effect_flag, "
                        + "CREATE_USER, CREATE_TIME, UPDATE_USER, UPDATE_TIME FROM benchmark_scheme "
                        + "WHERE seqno = ?",
                (rs, rowNum) -> mapScheme(rs), seqno.trim());
        return rows.isEmpty() ? null : rows.get(0);
    }

    public List<SchemeRow> findSchemesBySeqnos(Collection<String> seqnos) {
        if (seqnos == null || seqnos.isEmpty()) {
            return List.of();
        }
        Set<String> cleaned = cleanIds(seqnos);
        if (cleaned.isEmpty()) {
            return List.of();
        }
        String placeholders = String.join(",", Collections.nCopies(cleaned.size(), "?"));
        return List.copyOf(jdbc.query(
                "SELECT seqno, scheme_name, class_code, effective_date, effect_flag, "
                        + "CREATE_USER, CREATE_TIME, UPDATE_USER, UPDATE_TIME FROM benchmark_scheme "
                        + "WHERE seqno IN (" + placeholders + ") ORDER BY seqno",
                (rs, rowNum) -> mapScheme(rs), cleaned.toArray()));
    }

    public void insertScheme(SchemeRow row, String operator) {
        jdbc.update("INSERT INTO benchmark_scheme "
                        + "(seqno, scheme_name, class_code, effective_date, effect_flag, "
                        + "CREATE_USER, CREATE_DEPT, CREATE_TIME, UPDATE_USER, UPDATE_TIME) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP, ?, CURRENT_TIMESTAMP)",
                row.seqno(), row.schemeName(), row.classCode(),
                row.effectiveDate() == null ? null : Date.valueOf(row.effectiveDate()),
                Boolean.TRUE.equals(row.effectFlag()) ? 1 : 0, operator, null, operator);
    }

    public int updateScheme(SchemeRow row, String operator) {
        return jdbc.update("UPDATE benchmark_scheme SET scheme_name = ?, class_code = ?, "
                        + "effective_date = ?, effect_flag = ?, UPDATE_USER = ?, "
                        + "UPDATE_TIME = CURRENT_TIMESTAMP WHERE seqno = ?",
                row.schemeName(), row.classCode(),
                row.effectiveDate() == null ? null : Date.valueOf(row.effectiveDate()),
                Boolean.TRUE.equals(row.effectFlag()) ? 1 : 0, operator, row.seqno());
    }

    // ------------------------------------------------------------------ MySQL: effective dates / config

    public List<EffectiveDateRow> findEffectiveDates(String schemeSeqno) {
        if (schemeSeqno == null || schemeSeqno.isBlank()) {
            return List.of();
        }
        return List.copyOf(jdbc.query(
                "SELECT seqno, scheme_seqno, effective_date, is_initial, CREATE_USER, CREATE_TIME, "
                        + "UPDATE_USER, UPDATE_TIME FROM benchmark_effective_date "
                        + "WHERE scheme_seqno = ? ORDER BY is_initial DESC, effective_date",
                (rs, rowNum) -> mapEffectiveDate(rs), schemeSeqno.trim()));
    }

    public void insertEffectiveDate(EffectiveDateRow row, String operator) {
        jdbc.update("INSERT INTO benchmark_effective_date "
                        + "(seqno, scheme_seqno, effective_date, is_initial, CREATE_USER, "
                        + "CREATE_DEPT, CREATE_TIME, UPDATE_USER, UPDATE_TIME) "
                        + "VALUES (?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP, ?, CURRENT_TIMESTAMP)",
                row.seqno(), row.schemeSeqno(),
                row.effectiveDate() == null ? null : Date.valueOf(row.effectiveDate()),
                Boolean.TRUE.equals(row.initial()) ? 1 : 0, operator, null, operator);
    }

    public int updateEffectiveDate(EffectiveDateRow row, String operator) {
        return jdbc.update("UPDATE benchmark_effective_date SET scheme_seqno = ?, effective_date = ?, "
                        + "is_initial = ?, UPDATE_USER = ?, UPDATE_TIME = CURRENT_TIMESTAMP WHERE seqno = ?",
                row.schemeSeqno(),
                row.effectiveDate() == null ? null : Date.valueOf(row.effectiveDate()),
                Boolean.TRUE.equals(row.initial()) ? 1 : 0, operator, row.seqno());
    }

    public List<BenchmarkConfigRow> findBenchmarkConfigs(String effectiveDateSeqno) {
        if (effectiveDateSeqno == null || effectiveDateSeqno.isBlank()) {
            return List.of();
        }
        return List.copyOf(jdbc.query(
                "SELECT seqno, effective_date_seqno, class_code, parent_class_code, weight, "
                        + "benchmark_type, benchmark_id, benchmark_value, term_point, bp, is_edited, "
                        + "CREATE_USER, CREATE_TIME, UPDATE_USER, UPDATE_TIME FROM benchmark_config "
                        + "WHERE effective_date_seqno = ? ORDER BY class_code, seqno",
                (rs, rowNum) -> mapBenchmarkConfig(rs), effectiveDateSeqno.trim()));
    }

    public BenchmarkConfigRow findBenchmarkConfigBySeqno(String seqno) {
        if (seqno == null || seqno.isBlank()) {
            return null;
        }
        List<BenchmarkConfigRow> rows = jdbc.query(
                "SELECT seqno, effective_date_seqno, class_code, parent_class_code, weight, "
                        + "benchmark_type, benchmark_id, benchmark_value, term_point, bp, is_edited, "
                        + "CREATE_USER, CREATE_TIME, UPDATE_USER, UPDATE_TIME FROM benchmark_config "
                        + "WHERE seqno = ?",
                (rs, rowNum) -> mapBenchmarkConfig(rs), seqno.trim());
        return rows.isEmpty() ? null : rows.get(0);
    }

    public void insertBenchmarkConfig(BenchmarkConfigRow row, String operator) {
        jdbc.update("INSERT INTO benchmark_config "
                        + "(seqno, effective_date_seqno, class_code, parent_class_code, weight, "
                        + "benchmark_type, benchmark_id, benchmark_value, term_point, bp, is_edited, "
                        + "CREATE_USER, CREATE_DEPT, CREATE_TIME, UPDATE_USER, UPDATE_TIME) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP, ?, CURRENT_TIMESTAMP)",
                row.seqno(), row.effectiveDateSeqno(), row.classCode(), row.parentClassCode(),
                row.weight(), row.benchmarkType(), row.benchmarkId(), row.benchmarkValue(),
                row.termPoint(), row.bp(), Boolean.TRUE.equals(row.edited()) ? 1 : 0,
                operator, null, operator);
    }

    public int updateBenchmarkConfig(BenchmarkConfigRow row, String operator) {
        return jdbc.update("UPDATE benchmark_config SET effective_date_seqno = ?, class_code = ?, "
                        + "parent_class_code = ?, weight = ?, benchmark_type = ?, benchmark_id = ?, "
                        + "benchmark_value = ?, term_point = ?, bp = ?, is_edited = ?, "
                        + "UPDATE_USER = ?, UPDATE_TIME = CURRENT_TIMESTAMP WHERE seqno = ?",
                row.effectiveDateSeqno(), row.classCode(), row.parentClassCode(), row.weight(),
                row.benchmarkType(), row.benchmarkId(), row.benchmarkValue(), row.termPoint(),
                row.bp(), Boolean.TRUE.equals(row.edited()) ? 1 : 0, operator, row.seqno());
    }

    public int deleteBenchmarkConfig(String seqno) {
        return jdbc.update("DELETE FROM benchmark_config WHERE seqno = ?", seqno);
    }

    // ------------------------------------------------------------------ MySQL: invest_pool_list_log

    public List<InvestPoolLogRow> findInvestPoolLogs(String groupId, LocalDate opDate) {
        StringBuilder sql = new StringBuilder("SELECT " + String.join(", ", INVEST_POOL_LOG_COLUMNS)
                + " FROM invest_pool_list_log WHERE 1 = 1");
        List<Object> args = new ArrayList<>();
        if (groupId != null && !groupId.isBlank()) {
            sql.append(" AND GROUP_ID = ?");
            args.add(groupId.trim());
        }
        if (opDate != null) {
            sql.append(" AND OP_DATE >= ? AND OP_DATE < ?");
            args.add(Timestamp.valueOf(opDate.atStartOfDay()));
            args.add(Timestamp.valueOf(opDate.plusDays(1).atStartOfDay()));
        }
        sql.append(" ORDER BY OP_DATE DESC, GROUP_ID, SEC_ID");
        return List.copyOf(jdbc.query(sql.toString(), (rs, rowNum) -> mapInvestPoolLog(rs), args.toArray()));
    }

    public void insertInvestPoolLog(InvestPoolLogRow row, String operator) {
        LocalDateTime now = LocalDateTime.now();
        jdbc.update("INSERT INTO invest_pool_list_log (" + String.join(", ", INVEST_POOL_LOG_COLUMNS) + ") "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                row.groupId(), row.secId(), row.secName(),
                row.opDate() == null ? Timestamp.valueOf(now) : Timestamp.valueOf(row.opDate()),
                row.operatePs(), row.inputType(),
                row.createUser() == null ? operator : row.createUser(),
                row.createTime() == null ? Timestamp.valueOf(now) : Timestamp.valueOf(row.createTime()),
                operator, Timestamp.valueOf(now));
    }

    // ------------------------------------------------------------------ ClickHouse: benchmark

    public List<BenchmarkRow> findBenchmarks() {
        return List.copyOf(ckJdbc.query(
                "SELECT " + String.join(", ", BENCHMARK_COLUMNS) + " FROM dwd_mkt_benchmark "
                        + "WHERE _sign = 1 ORDER BY BENCHMARK_ID",
                (rs, rowNum) -> mapBenchmark(rs)));
    }

    public BenchmarkRow findBenchmarkById(String benchmarkId) {
        if (benchmarkId == null || benchmarkId.isBlank()) {
            return null;
        }
        List<BenchmarkRow> rows = ckJdbc.query(
                "SELECT " + String.join(", ", BENCHMARK_COLUMNS) + " FROM dwd_mkt_benchmark "
                        + "WHERE _sign = 1 AND BENCHMARK_ID = ? ORDER BY CREATE_TIME DESC LIMIT 1",
                (rs, rowNum) -> mapBenchmark(rs), benchmarkId.trim());
        return rows.isEmpty() ? null : rows.get(0);
    }

    public void upsertBenchmark(BenchmarkRow row, String operator) {
        LocalDateTime now = LocalDateTime.now();
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("BENCHMARK_ID", row.benchmarkId());
        values.put("BENCHMARK_NAME", row.benchmarkName());
        values.put("BENCHMARK_TYPE", row.benchmarkType());
        values.put("INPUT_TYPE", defaultString(row.inputType()));
        values.put("PUB_DATE", dateOrNull(row.pubDate()));
        values.put("INCOME_TYPE", row.incomeType());
        values.put("BENCHMARK_DATE", dateOrNull(row.benchmarkDate()));
        values.put("BENCHMARK_POINTS", row.benchmarkPoints());
        values.put("CREATE_USER", defaultString(operator));
        values.put("CREATE_TIME", Timestamp.valueOf(now));
        values.put("UPDATE_USER", defaultString(operator));
        values.put("UPDATE_TIME", Timestamp.valueOf(now));
        writePlan("dwd_mkt_benchmark", List.of("BENCHMARK_ID"), BENCHMARK_COLUMNS, values,
                DataSourceDialectSpi.BatchWritePlan.WriteOperation.UPSERT);
    }

    public List<BenchmarkDetRow> findBenchmarkDets(String benchmarkId, LocalDate validDate) {
        StringBuilder sql = new StringBuilder("SELECT " + String.join(", ", BENCHMARK_DET_COLUMNS)
                + " FROM dwd_mkt_benchmark_det WHERE _sign = 1 AND BENCHMARK_ID = ?");
        List<Object> args = new ArrayList<>();
        args.add(benchmarkId);
        if (validDate != null) {
            sql.append(" AND VALID_DATE = ?");
            args.add(Date.valueOf(validDate));
        }
        sql.append(" ORDER BY VALID_DATE DESC, SEC_NO");
        return List.copyOf(ckJdbc.query(sql.toString(), (rs, rowNum) -> mapBenchmarkDet(rs), args.toArray()));
    }

    public void upsertBenchmarkDet(BenchmarkDetRow row, String operator) {
        LocalDateTime now = LocalDateTime.now();
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("BENCHMARK_ID", row.benchmarkId());
        values.put("VALID_DATE", Date.valueOf(row.validDate() == null ? LocalDate.now() : row.validDate()));
        values.put("INVALID_DATE", dateOrNull(row.invalidDate()));
        values.put("B_E_TYPE", row.beType());
        values.put("WEIGHT", row.weight());
        values.put("B_ELEMENT_Z", row.beElementZ());
        values.put("B_ELEMENT_G", row.beElementG());
        values.put("INPUT_TYPE", defaultString(row.inputType()));
        values.put("SEC_NO", row.secNo());
        values.put("BASICDATA_TYPE", row.basicdataType());
        values.put("K_POINT", row.kPoint());
        values.put("INT_CURVE_TYPE", row.intCurveType());
        values.put("CREATE_USER", defaultString(operator));
        values.put("CREATE_TIME", Timestamp.valueOf(now));
        values.put("UPDATE_USER", defaultString(operator));
        values.put("UPDATE_TIME", Timestamp.valueOf(now));
        writePlan("dwd_mkt_benchmark_det", List.of("SEC_NO"), BENCHMARK_DET_COLUMNS, values,
                DataSourceDialectSpi.BatchWritePlan.WriteOperation.UPSERT);
    }

    public List<BenchmarkQuoteRow> findBenchmarkQuotes(String benchmarkId, LocalDate startDate, LocalDate endDate) {
        StringBuilder sql = new StringBuilder("SELECT " + String.join(", ", BENCHMARK_QUOTE_COLUMNS)
                + " FROM dwd_mkt_benchmark_quote WHERE _sign = 1 AND BENCHMARK_ID = ?");
        List<Object> args = new ArrayList<>();
        args.add(benchmarkId);
        appendDateRange(sql, args, "VALID_DATE", startDate, endDate);
        sql.append(" ORDER BY VALID_DATE, BENCHMARK_ID");
        return List.copyOf(ckJdbc.query(sql.toString(), (rs, rowNum) -> mapBenchmarkQuote(rs), args.toArray()));
    }

    public void upsertBenchmarkQuote(BenchmarkQuoteRow row, String operator) {
        LocalDateTime now = LocalDateTime.now();
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("BENCHMARK_ID", row.benchmarkId());
        values.put("VALID_DATE", Date.valueOf(row.validDate() == null ? LocalDate.now() : row.validDate()));
        values.put("S_DQ_CLOSE", row.close());
        values.put("S_DQ_PCTCHANGE", row.pctChange());
        values.put("INPUT_TYPE", defaultString(row.inputType()));
        values.put("CREATE_USER", defaultString(operator));
        values.put("CREATE_TIME", Timestamp.valueOf(now));
        values.put("UPDATE_USER", defaultString(operator));
        values.put("UPDATE_TIME", Timestamp.valueOf(now));
        writePlan("dwd_mkt_benchmark_quote", List.of("BENCHMARK_ID", "VALID_DATE"),
                BENCHMARK_QUOTE_COLUMNS, values, DataSourceDialectSpi.BatchWritePlan.WriteOperation.UPSERT);
    }

    // ------------------------------------------------------------------ ClickHouse: index / rate

    public List<IndexRow> findIndices() {
        return List.copyOf(ckJdbc.query(
                "SELECT " + String.join(", ", INDEX_COLUMNS) + " FROM dwd_mkt_index "
                        + "WHERE _sign = 1 ORDER BY INDEX_CODE",
                (rs, rowNum) -> mapIndex(rs)));
    }

    public void upsertIndex(IndexRow row, String operator) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("INDEX_CODE", row.indexCode());
        values.put("INDEX_NAME", row.indexName());
        values.put("EFFECTFLAG", row.effectFlag());
        values.put("REMARK", row.remark());
        values.put("CCY", row.ccy());
        values.put("CUSTOM_INDEX_TYPE", row.customIndexType());
        values.put("INDEX_KIND", row.indexKind());
        values.put("BENCHMARK_DATE", dateOrNull(row.benchmarkDate()));
        values.put("BENCHMARK_POINTS", row.benchmarkPoints());
        values.put("WEIGHTING_PATTERN", row.weightingPattern());
        writePlan("dwd_mkt_index", List.of("INDEX_CODE"), INDEX_COLUMNS, values,
                DataSourceDialectSpi.BatchWritePlan.WriteOperation.UPSERT);
    }

    public List<IndexMemberRow> findIndexMembers(String indexCode, LocalDate validDate) {
        StringBuilder sql = new StringBuilder("SELECT " + String.join(", ", INDEX_MEMBER_COLUMNS)
                + " FROM dwd_mkt_index_member WHERE _sign = 1 AND INDEX_CODE = ?");
        List<Object> args = new ArrayList<>();
        args.add(indexCode);
        if (validDate != null) {
            sql.append(" AND VALID_DATE = ?");
            args.add(Date.valueOf(validDate));
        }
        sql.append(" ORDER BY SEQ_NO");
        return List.copyOf(ckJdbc.query(sql.toString(), (rs, rowNum) -> mapIndexMember(rs), args.toArray()));
    }

    public void upsertIndexMember(IndexMemberRow row, String operator) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("SEQ_NO", row.seqNo());
        values.put("INDEX_CODE", row.indexCode());
        values.put("VALID_DATE", Date.valueOf(row.validDate() == null ? LocalDate.now() : row.validDate()));
        values.put("INVALID_DATE", dateOrNull(row.invalidDate()));
        values.put("CFQDM", row.cfqdm());
        values.put("CFQMC", row.cfqmc());
        values.put("WEIGHT", row.weight());
        values.put("INPUT_TYPE", row.inputType());
        values.put("CFQTYPE", row.cfqType());
        writePlan("dwd_mkt_index_member", List.of("SEQ_NO"), INDEX_MEMBER_COLUMNS, values,
                DataSourceDialectSpi.BatchWritePlan.WriteOperation.UPSERT);
    }

    public List<IndexQuoteRow> findIndexQuotes(String indexCode, LocalDate startDate, LocalDate endDate) {
        StringBuilder sql = new StringBuilder("SELECT " + String.join(", ", INDEX_QUOTE_COLUMNS)
                + " FROM dwd_mkt_index_quote WHERE _sign = 1 AND INDEX_CODE = ?");
        List<Object> args = new ArrayList<>();
        args.add(indexCode);
        appendDateRange(sql, args, "VALID_DATE", startDate, endDate);
        sql.append(" ORDER BY VALID_DATE, INDEX_CODE");
        return List.copyOf(ckJdbc.query(sql.toString(), (rs, rowNum) -> mapIndexQuote(rs), args.toArray()));
    }

    public void upsertIndexQuote(IndexQuoteRow row, String operator) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("INDEX_CODE", row.indexCode());
        values.put("VALID_DATE", Date.valueOf(row.validDate() == null ? LocalDate.now() : row.validDate()));
        values.put("INVALID_DATE", dateOrNull(row.invalidDate()));
        values.put("CRNCY_CODE", row.currency());
        values.put("S_DQ_OPEN", row.open());
        values.put("S_DQ_HIGH", row.high());
        values.put("S_DQ_LOW", row.low());
        values.put("S_DQ_CLOSE", row.close());
        values.put("S_DQ_CHANGE", row.change());
        values.put("S_DQ_PCTCHANGE", row.pctChange());
        writePlan("dwd_mkt_index_quote", List.of("INDEX_CODE", "VALID_DATE"), INDEX_QUOTE_COLUMNS, values,
                DataSourceDialectSpi.BatchWritePlan.WriteOperation.UPSERT);
    }

    public List<RateRow> findRates() {
        return List.copyOf(ckJdbc.query(
                "SELECT " + String.join(", ", RATE_COLUMNS) + " FROM dwd_mkt_rate "
                        + "WHERE _sign = 1 ORDER BY INT_RATE_ID",
                (rs, rowNum) -> mapRate(rs)));
    }

    public void upsertRate(RateRow row) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("INT_RATE_ID", row.intRateId());
        values.put("INT_RATE_NAME", row.intRateName());
        values.put("CCY", row.ccy());
        values.put("EFFECTFLAG", row.effectFlag());
        values.put("REMARK", row.remark());
        values.put("INT_RATE_TYPE", row.intRateType());
        values.put("PUB_DATE", dateOrNull(row.pubDate()));
        values.put("REPO_DAYS_START", row.repoDaysStart());
        values.put("REPO_DAYS_END", row.repoDaysEnd());
        writePlan("dwd_mkt_rate", List.of("INT_RATE_ID"), RATE_COLUMNS, values,
                DataSourceDialectSpi.BatchWritePlan.WriteOperation.UPSERT);
    }

    // ------------------------------------------------------------------ ClickHouse: risk-free rate (SEC_NQ)

    public List<RiskFreeRateRow> findRiskFreeRates() {
        return List.copyOf(ckJdbc.query(
                "SELECT " + String.join(", ", RISK_FREE_RATE_COLUMNS) + " FROM dwd_ast_risk_free_rate "
                        + "WHERE _sign = 1 ORDER BY SEC_NQ",
                (rs, rowNum) -> mapRiskFreeRate(rs)));
    }

    public RiskFreeRateRow findRiskFreeRate(String secNq) {
        if (secNq == null || secNq.isBlank()) {
            return null;
        }
        List<RiskFreeRateRow> rows = ckJdbc.query(
                "SELECT " + String.join(", ", RISK_FREE_RATE_COLUMNS) + " FROM dwd_ast_risk_free_rate "
                        + "WHERE _sign = 1 AND SEC_NQ = ? ORDER BY UPDATE_TIME DESC LIMIT 1",
                (rs, rowNum) -> mapRiskFreeRate(rs), secNq.trim());
        return rows.isEmpty() ? null : rows.get(0);
    }

    /**
     * Writes {@code dwd_ast_risk_free_rate}; the sort key column is {@code SEC_NQ} (never SEC_NO).
     */
    public void upsertRiskFreeRate(RiskFreeRateRow row, String operator) {
        if (row == null || row.secNq() == null || row.secNq().isBlank()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "无风险利率代码 SEC_NQ 不能为空");
        }
        LocalDateTime now = LocalDateTime.now();
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("SEC_NQ", row.secNq().trim());
        values.put("PORT_ID", row.portId());
        values.put("INT_RATE_ID", row.intRateId());
        values.put("IS_CURRENCY", row.currency());
        values.put("INPUT_TYPE", row.inputType());
        values.put("CREATE_USER", defaultString(row.createUser() == null ? operator : row.createUser()));
        values.put("CREATE_TIME", row.createTime() == null ? Timestamp.valueOf(now)
                : Timestamp.valueOf(row.createTime()));
        values.put("UPDATE_USER", defaultString(operator));
        values.put("UPDATE_TIME", Timestamp.valueOf(now));
        writePlan("dwd_ast_risk_free_rate", List.of("SEC_NQ"), RISK_FREE_RATE_COLUMNS, values,
                DataSourceDialectSpi.BatchWritePlan.WriteOperation.UPSERT);
    }

    // ------------------------------------------------------------------ ClickHouse: invest pool / groups

    public List<InvestPoolRow> findInvestPool(String groupId, LocalDate validDate) {
        StringBuilder sql = new StringBuilder("SELECT " + String.join(", ", INVEST_POOL_COLUMNS)
                + " FROM dwd_invest_pool_list WHERE _sign = 1");
        List<Object> args = new ArrayList<>();
        if (groupId != null && !groupId.isBlank()) {
            sql.append(" AND GROUP_ID = ?");
            args.add(groupId.trim());
        }
        if (validDate != null) {
            sql.append(" AND VALID_DATE <= ? AND (INVALID_DATE IS NULL OR INVALID_DATE > ?)");
            args.add(Date.valueOf(validDate));
            args.add(Date.valueOf(validDate));
        }
        sql.append(" ORDER BY GROUP_ID, OP_DATE DESC, SEC_ID");
        return List.copyOf(ckJdbc.query(sql.toString(), (rs, rowNum) -> mapInvestPool(rs), args.toArray()));
    }

    public void upsertInvestPool(InvestPoolRow row, String operator) {
        LocalDateTime now = LocalDateTime.now();
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("GROUP_ID", row.groupId());
        values.put("OP_DATE", Timestamp.valueOf(row.opDate() == null ? now : row.opDate()));
        values.put("SEC_NAME", row.secName());
        values.put("SEC_ID", row.secId());
        values.put("INPUT_TYPE", row.inputType());
        values.put("OPERATE_PS", row.operatePs());
        values.put("VALID_DATE", Date.valueOf(row.validDate() == null ? LocalDate.now() : row.validDate()));
        values.put("INVALID_DATE", dateOrNull(row.invalidDate()));
        values.put("CREATE_USER", defaultString(operator));
        values.put("CREATE_TIME", Timestamp.valueOf(now));
        values.put("UPDATE_USER", defaultString(operator));
        values.put("UPDATE_TIME", Timestamp.valueOf(now));
        writePlan("dwd_invest_pool_list", List.of("GROUP_ID", "OP_DATE", "SEC_ID"),
                INVEST_POOL_COLUMNS, values, DataSourceDialectSpi.BatchWritePlan.WriteOperation.UPSERT);
    }

    public List<PtlGroupRow> findPtlGroups() {
        return List.copyOf(ckJdbc.query(
                "SELECT " + String.join(", ", PTL_GROUP_COLUMNS) + " FROM dwd_ptl_group "
                        + "WHERE _sign = 1 ORDER BY GROUP_ID",
                (rs, rowNum) -> mapPtlGroup(rs)));
    }

    public void upsertPtlGroup(PtlGroupRow row, String operator) {
        LocalDateTime now = LocalDateTime.now();
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("GROUP_ID", row.groupId());
        values.put("GROUP_NAME", row.groupName());
        values.put("INPUT_TYPE", defaultString(row.inputType()));
        values.put("LIST_PROPERTIES", row.listProperties());
        values.put("I_P_TYPE", row.ipType());
        values.put("VALID_DATE", dateOrNull(row.validDate()));
        values.put("CLASSIFY", row.classify());
        values.put("CREATE_USER", defaultString(operator));
        values.put("CREATE_TIME", Timestamp.valueOf(now));
        values.put("UPDATE_USER", defaultString(operator));
        values.put("UPDATE_TIME", Timestamp.valueOf(now));
        writePlan("dwd_ptl_group", List.of("GROUP_ID"), PTL_GROUP_COLUMNS, values,
                DataSourceDialectSpi.BatchWritePlan.WriteOperation.UPSERT);
    }

    public List<PtlGroupFundRow> findPtlGroupFunds(String groupId) {
        StringBuilder sql = new StringBuilder("SELECT " + String.join(", ", PTL_GROUP_FUND_COLUMNS)
                + " FROM dwd_ptl_group_fund WHERE _sign = 1");
        List<Object> args = new ArrayList<>();
        if (groupId != null && !groupId.isBlank()) {
            sql.append(" AND GROUP_ID = ?");
            args.add(groupId.trim());
        }
        sql.append(" ORDER BY GROUP_ID, SEC_ID, VALID_DATE DESC");
        return List.copyOf(ckJdbc.query(sql.toString(), (rs, rowNum) -> mapPtlGroupFund(rs), args.toArray()));
    }

    /**
     * Writes {@code dwd_ptl_group_fund} after validating/filling all 16 non-nullable columns
     * that have no default value in the real ClickHouse schema.
     */
    public void upsertPtlGroupFund(PtlGroupFundRow row, String operator) {
        if (row == null || row.groupId() == null || row.groupId().isBlank()
                || row.secId() == null || row.secId().isBlank()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "分组代码与标的代码不能为空");
        }
        LocalDateTime now = LocalDateTime.now();
        LocalDate today = LocalDate.now();
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("GROUP_ID", row.groupId().trim());
        values.put("SEC_ID", row.secId().trim());
        values.put("SEC_NAME", row.secName());
        values.put("INPUT_TYPE", defaultString(row.inputType()));
        values.put("NONSTANDARD_LIMIT", row.nonstandardLimit());
        values.put("STOCK_LIMIT", row.stockLimit());
        values.put("PO_LIMIT", row.poLimit());
        values.put("ENTRUST_LIMIT", row.entrustLimit());
        values.put("SYNC_DATE", Date.valueOf(row.syncDate() == null ? today : row.syncDate()));
        values.put("FIRST_ACCESS_DATE", Timestamp.valueOf(
                row.firstAccessDate() == null ? now : row.firstAccessDate()));
        values.put("IS_REGULATORY_REPORTING",
                defaultString(row.isRegulatoryReporting() == null ? "N" : row.isRegulatoryReporting()));
        values.put("REGULATORY_REPORTING_DATE", Timestamp.valueOf(
                row.regulatoryReportingDate() == null ? now : row.regulatoryReportingDate()));
        values.put("IS_DURATION_EVALUATE",
                defaultString(row.isDurationEvaluate() == null ? "N" : row.isDurationEvaluate()));
        values.put("DURATION_EVALUATE_DATE", Timestamp.valueOf(
                row.durationEvaluateDate() == null ? now : row.durationEvaluateDate()));
        values.put("FIRST_ACCESS_DEPT", defaultString(row.firstAccessDept()));
        values.put("CATEGORY_LIST", defaultString(row.categoryList()));
        values.put("VALID_DATE", Date.valueOf(row.validDate() == null ? today : row.validDate()));
        values.put("INVALID_DATE", dateOrNull(row.invalidDate()));
        values.put("CREATE_USER", defaultString(operator));
        values.put("CREATE_TIME", Timestamp.valueOf(now));
        values.put("UPDATE_USER", defaultString(operator));
        values.put("UPDATE_TIME", Timestamp.valueOf(now));
        writePlan("dwd_ptl_group_fund", List.of("GROUP_ID", "SEC_ID", "VALID_DATE"),
                PTL_GROUP_FUND_COLUMNS, values, DataSourceDialectSpi.BatchWritePlan.WriteOperation.UPSERT);
    }

    // ------------------------------------------------------------------ shared helpers

    private void writePlan(String table, List<String> keys, List<String> columns,
                           Map<String, Object> values,
                           DataSourceDialectSpi.BatchWritePlan.WriteOperation operation) {
        DataSourceDialectSpi.BatchWritePlan plan = new DataSourceDialectSpi.BatchWritePlan(
                table, keys, columns, List.of(values), operation, 1, true);
        DataSourceDialectSpi.BatchWriteResult result = collapseWriter.write(plan);
        if (result == null || !result.committed()) {
            throw new PlatformException(ErrorCode.SYSTEM_ERROR,
                    "主数据写入失败(" + table + "): " + (result == null ? "无返回" : result.errorMessage()));
        }
    }

    private static void appendDateRange(StringBuilder sql, List<Object> args, String column,
                                        LocalDate startDate, LocalDate endDate) {
        if (startDate != null) {
            sql.append(" AND ").append(column).append(" >= ?");
            args.add(Date.valueOf(startDate));
        }
        if (endDate != null) {
            sql.append(" AND ").append(column).append(" <= ?");
            args.add(Date.valueOf(endDate));
        }
    }

    private static Set<String> cleanIds(Collection<String> ids) {
        Set<String> cleaned = new LinkedHashSet<>();
        for (String id : ids) {
            if (id != null && !id.isBlank()) {
                cleaned.add(id.trim());
            }
        }
        return cleaned;
    }

    private static Date dateOrNull(LocalDate date) {
        return date == null ? null : Date.valueOf(date);
    }

    private static String defaultString(String value) {
        return value == null ? "" : value;
    }

    private static LocalDate localDate(ResultSet rs, String column) throws SQLException {
        Date date = rs.getDate(column);
        return date == null ? null : date.toLocalDate();
    }

    private static LocalDateTime localDateTime(ResultSet rs, String column) throws SQLException {
        Timestamp ts = rs.getTimestamp(column);
        return ts == null ? null : ts.toLocalDateTime();
    }

    private static SchemeRow mapScheme(ResultSet rs) throws SQLException {
        return new SchemeRow(
                rs.getString("seqno"),
                rs.getString("scheme_name"),
                rs.getString("class_code"),
                localDate(rs, "effective_date"),
                rs.getInt("effect_flag") == 1,
                rs.getString("CREATE_USER"),
                localDateTime(rs, "CREATE_TIME"),
                rs.getString("UPDATE_USER"),
                localDateTime(rs, "UPDATE_TIME"));
    }

    private static EffectiveDateRow mapEffectiveDate(ResultSet rs) throws SQLException {
        return new EffectiveDateRow(
                rs.getString("seqno"),
                rs.getString("scheme_seqno"),
                localDate(rs, "effective_date"),
                rs.getInt("is_initial") == 1,
                rs.getString("CREATE_USER"),
                localDateTime(rs, "CREATE_TIME"),
                rs.getString("UPDATE_USER"),
                localDateTime(rs, "UPDATE_TIME"));
    }

    private static BenchmarkConfigRow mapBenchmarkConfig(ResultSet rs) throws SQLException {
        return new BenchmarkConfigRow(
                rs.getString("seqno"),
                rs.getString("effective_date_seqno"),
                rs.getString("class_code"),
                rs.getString("parent_class_code"),
                rs.getBigDecimal("weight"),
                rs.getString("benchmark_type"),
                rs.getString("benchmark_id"),
                rs.getBigDecimal("benchmark_value"),
                rs.getBigDecimal("term_point"),
                rs.getBigDecimal("bp"),
                rs.getInt("is_edited") == 1,
                rs.getString("CREATE_USER"),
                localDateTime(rs, "CREATE_TIME"),
                rs.getString("UPDATE_USER"),
                localDateTime(rs, "UPDATE_TIME"));
    }

    private static InvestPoolLogRow mapInvestPoolLog(ResultSet rs) throws SQLException {
        return new InvestPoolLogRow(
                rs.getString("GROUP_ID"),
                rs.getString("SEC_ID"),
                rs.getString("SEC_NAME"),
                localDateTime(rs, "OP_DATE"),
                rs.getString("OPERATE_PS"),
                rs.getString("INPUT_TYPE"),
                rs.getString("CREATE_USER"),
                localDateTime(rs, "CREATE_TIME"),
                rs.getString("UPDATE_USER"),
                localDateTime(rs, "UPDATE_TIME"));
    }

    private static BenchmarkRow mapBenchmark(ResultSet rs) throws SQLException {
        return new BenchmarkRow(
                rs.getString("BENCHMARK_ID"),
                rs.getString("BENCHMARK_NAME"),
                rs.getString("BENCHMARK_TYPE"),
                rs.getString("INPUT_TYPE"),
                localDate(rs, "PUB_DATE"),
                rs.getString("INCOME_TYPE"),
                localDate(rs, "BENCHMARK_DATE"),
                rs.getBigDecimal("BENCHMARK_POINTS"),
                rs.getString("CREATE_USER"),
                localDateTime(rs, "CREATE_TIME"),
                rs.getString("UPDATE_USER"),
                localDateTime(rs, "UPDATE_TIME"));
    }

    private static BenchmarkDetRow mapBenchmarkDet(ResultSet rs) throws SQLException {
        return new BenchmarkDetRow(
                rs.getString("BENCHMARK_ID"),
                localDate(rs, "VALID_DATE"),
                localDate(rs, "INVALID_DATE"),
                rs.getString("B_E_TYPE"),
                rs.getBigDecimal("WEIGHT"),
                rs.getString("B_ELEMENT_Z"),
                rs.getBigDecimal("B_ELEMENT_G"),
                rs.getString("INPUT_TYPE"),
                rs.getString("SEC_NO"),
                rs.getString("BASICDATA_TYPE"),
                rs.getBigDecimal("K_POINT"),
                rs.getString("INT_CURVE_TYPE"),
                rs.getString("CREATE_USER"),
                localDateTime(rs, "CREATE_TIME"),
                rs.getString("UPDATE_USER"),
                localDateTime(rs, "UPDATE_TIME"));
    }

    private static BenchmarkQuoteRow mapBenchmarkQuote(ResultSet rs) throws SQLException {
        return new BenchmarkQuoteRow(
                rs.getString("BENCHMARK_ID"),
                localDate(rs, "VALID_DATE"),
                rs.getBigDecimal("S_DQ_CLOSE"),
                rs.getBigDecimal("S_DQ_PCTCHANGE"),
                rs.getString("INPUT_TYPE"),
                rs.getString("CREATE_USER"),
                localDateTime(rs, "CREATE_TIME"),
                rs.getString("UPDATE_USER"),
                localDateTime(rs, "UPDATE_TIME"));
    }

    private static IndexRow mapIndex(ResultSet rs) throws SQLException {
        return new IndexRow(
                rs.getString("INDEX_CODE"),
                rs.getString("INDEX_NAME"),
                rs.getString("EFFECTFLAG"),
                rs.getString("REMARK"),
                rs.getString("CCY"),
                rs.getString("CUSTOM_INDEX_TYPE"),
                rs.getString("INDEX_KIND"),
                localDate(rs, "BENCHMARK_DATE"),
                rs.getBigDecimal("BENCHMARK_POINTS"),
                rs.getString("WEIGHTING_PATTERN"));
    }

    private static IndexMemberRow mapIndexMember(ResultSet rs) throws SQLException {
        return new IndexMemberRow(
                rs.getString("SEQ_NO"),
                rs.getString("INDEX_CODE"),
                localDate(rs, "VALID_DATE"),
                localDate(rs, "INVALID_DATE"),
                rs.getString("CFQDM"),
                rs.getString("CFQMC"),
                rs.getBigDecimal("WEIGHT"),
                rs.getString("INPUT_TYPE"),
                rs.getString("CFQTYPE"));
    }

    private static IndexQuoteRow mapIndexQuote(ResultSet rs) throws SQLException {
        return new IndexQuoteRow(
                rs.getString("INDEX_CODE"),
                localDate(rs, "VALID_DATE"),
                localDate(rs, "INVALID_DATE"),
                rs.getString("CRNCY_CODE"),
                rs.getBigDecimal("S_DQ_OPEN"),
                rs.getBigDecimal("S_DQ_HIGH"),
                rs.getBigDecimal("S_DQ_LOW"),
                rs.getBigDecimal("S_DQ_CLOSE"),
                rs.getBigDecimal("S_DQ_CHANGE"),
                rs.getBigDecimal("S_DQ_PCTCHANGE"));
    }

    private static RateRow mapRate(ResultSet rs) throws SQLException {
        return new RateRow(
                rs.getString("INT_RATE_ID"),
                rs.getString("INT_RATE_NAME"),
                rs.getString("CCY"),
                rs.getString("EFFECTFLAG"),
                rs.getString("REMARK"),
                rs.getString("INT_RATE_TYPE"),
                localDate(rs, "PUB_DATE"),
                rs.getBigDecimal("REPO_DAYS_START"),
                rs.getBigDecimal("REPO_DAYS_END"));
    }

    private static RiskFreeRateRow mapRiskFreeRate(ResultSet rs) throws SQLException {
        return new RiskFreeRateRow(
                rs.getString("SEC_NQ"),
                rs.getString("PORT_ID"),
                rs.getString("INT_RATE_ID"),
                rs.getString("IS_CURRENCY"),
                rs.getString("INPUT_TYPE"),
                rs.getString("CREATE_USER"),
                localDateTime(rs, "CREATE_TIME"),
                rs.getString("UPDATE_USER"),
                localDateTime(rs, "UPDATE_TIME"));
    }

    private static InvestPoolRow mapInvestPool(ResultSet rs) throws SQLException {
        return new InvestPoolRow(
                rs.getString("GROUP_ID"),
                localDateTime(rs, "OP_DATE"),
                rs.getString("SEC_NAME"),
                rs.getString("SEC_ID"),
                rs.getString("INPUT_TYPE"),
                rs.getString("OPERATE_PS"),
                localDate(rs, "VALID_DATE"),
                localDate(rs, "INVALID_DATE"),
                rs.getString("CREATE_USER"),
                localDateTime(rs, "CREATE_TIME"),
                rs.getString("UPDATE_USER"),
                localDateTime(rs, "UPDATE_TIME"));
    }

    private static PtlGroupRow mapPtlGroup(ResultSet rs) throws SQLException {
        return new PtlGroupRow(
                rs.getString("GROUP_ID"),
                rs.getString("GROUP_NAME"),
                rs.getString("INPUT_TYPE"),
                rs.getString("LIST_PROPERTIES"),
                rs.getString("I_P_TYPE"),
                localDate(rs, "VALID_DATE"),
                rs.getString("CLASSIFY"),
                rs.getString("CREATE_USER"),
                localDateTime(rs, "CREATE_TIME"),
                rs.getString("UPDATE_USER"),
                localDateTime(rs, "UPDATE_TIME"));
    }

    private static PtlGroupFundRow mapPtlGroupFund(ResultSet rs) throws SQLException {
        return new PtlGroupFundRow(
                rs.getString("GROUP_ID"),
                rs.getString("SEC_ID"),
                rs.getString("SEC_NAME"),
                rs.getString("INPUT_TYPE"),
                rs.getBigDecimal("NONSTANDARD_LIMIT"),
                rs.getBigDecimal("STOCK_LIMIT"),
                rs.getBigDecimal("PO_LIMIT"),
                rs.getBigDecimal("ENTRUST_LIMIT"),
                localDate(rs, "SYNC_DATE"),
                localDateTime(rs, "FIRST_ACCESS_DATE"),
                rs.getString("IS_REGULATORY_REPORTING"),
                localDateTime(rs, "REGULATORY_REPORTING_DATE"),
                rs.getString("IS_DURATION_EVALUATE"),
                localDateTime(rs, "DURATION_EVALUATE_DATE"),
                rs.getString("FIRST_ACCESS_DEPT"),
                rs.getString("CATEGORY_LIST"),
                localDate(rs, "VALID_DATE"),
                localDate(rs, "INVALID_DATE"),
                rs.getString("CREATE_USER"),
                localDateTime(rs, "CREATE_TIME"),
                rs.getString("UPDATE_USER"),
                localDateTime(rs, "UPDATE_TIME"));
    }

    public record SchemeRow(String seqno,
                            String schemeName,
                            String classCode,
                            LocalDate effectiveDate,
                            Boolean effectFlag,
                            String createUser,
                            LocalDateTime createTime,
                            String updateUser,
                            LocalDateTime updateTime) {
    }

    public record EffectiveDateRow(String seqno,
                                   String schemeSeqno,
                                   LocalDate effectiveDate,
                                   Boolean initial,
                                   String createUser,
                                   LocalDateTime createTime,
                                   String updateUser,
                                   LocalDateTime updateTime) {
    }

    public record BenchmarkConfigRow(String seqno,
                                     String effectiveDateSeqno,
                                     String classCode,
                                     String parentClassCode,
                                     BigDecimal weight,
                                     String benchmarkType,
                                     String benchmarkId,
                                     BigDecimal benchmarkValue,
                                     BigDecimal termPoint,
                                     BigDecimal bp,
                                     Boolean edited,
                                     String createUser,
                                     LocalDateTime createTime,
                                     String updateUser,
                                     LocalDateTime updateTime) {
    }

    public record InvestPoolLogRow(String groupId,
                                   String secId,
                                   String secName,
                                   LocalDateTime opDate,
                                   String operatePs,
                                   String inputType,
                                   String createUser,
                                   LocalDateTime createTime,
                                   String updateUser,
                                   LocalDateTime updateTime) {
    }

    public record BenchmarkRow(String benchmarkId,
                               String benchmarkName,
                               String benchmarkType,
                               String inputType,
                               LocalDate pubDate,
                               String incomeType,
                               LocalDate benchmarkDate,
                               BigDecimal benchmarkPoints,
                               String createUser,
                               LocalDateTime createTime,
                               String updateUser,
                               LocalDateTime updateTime) {
    }

    public record BenchmarkDetRow(String benchmarkId,
                                  LocalDate validDate,
                                  LocalDate invalidDate,
                                  String beType,
                                  BigDecimal weight,
                                  String beElementZ,
                                  BigDecimal beElementG,
                                  String inputType,
                                  String secNo,
                                  String basicdataType,
                                  BigDecimal kPoint,
                                  String intCurveType,
                                  String createUser,
                                  LocalDateTime createTime,
                                  String updateUser,
                                  LocalDateTime updateTime) {
    }

    public record BenchmarkQuoteRow(String benchmarkId,
                                    LocalDate validDate,
                                    BigDecimal close,
                                    BigDecimal pctChange,
                                    String inputType,
                                    String createUser,
                                    LocalDateTime createTime,
                                    String updateUser,
                                    LocalDateTime updateTime) {
    }

    public record IndexRow(String indexCode,
                           String indexName,
                           String effectFlag,
                           String remark,
                           String ccy,
                           String customIndexType,
                           String indexKind,
                           LocalDate benchmarkDate,
                           BigDecimal benchmarkPoints,
                           String weightingPattern) {
    }

    public record IndexMemberRow(String seqNo,
                                 String indexCode,
                                 LocalDate validDate,
                                 LocalDate invalidDate,
                                 String cfqdm,
                                 String cfqmc,
                                 BigDecimal weight,
                                 String inputType,
                                 String cfqType) {
    }

    public record IndexQuoteRow(String indexCode,
                                LocalDate validDate,
                                LocalDate invalidDate,
                                String currency,
                                BigDecimal open,
                                BigDecimal high,
                                BigDecimal low,
                                BigDecimal close,
                                BigDecimal change,
                                BigDecimal pctChange) {
    }

    public record RateRow(String intRateId,
                          String intRateName,
                          String ccy,
                          String effectFlag,
                          String remark,
                          String intRateType,
                          LocalDate pubDate,
                          BigDecimal repoDaysStart,
                          BigDecimal repoDaysEnd) {
    }

    public record RiskFreeRateRow(String secNq,
                                  String portId,
                                  String intRateId,
                                  String currency,
                                  String inputType,
                                  String createUser,
                                  LocalDateTime createTime,
                                  String updateUser,
                                  LocalDateTime updateTime) {
    }

    public record InvestPoolRow(String groupId,
                                LocalDateTime opDate,
                                String secName,
                                String secId,
                                String inputType,
                                String operatePs,
                                LocalDate validDate,
                                LocalDate invalidDate,
                                String createUser,
                                LocalDateTime createTime,
                                String updateUser,
                                LocalDateTime updateTime) {
    }

    public record PtlGroupRow(String groupId,
                              String groupName,
                              String inputType,
                              String listProperties,
                              String ipType,
                              LocalDate validDate,
                              String classify,
                              String createUser,
                              LocalDateTime createTime,
                              String updateUser,
                              LocalDateTime updateTime) {
    }

    public record PtlGroupFundRow(String groupId,
                                  String secId,
                                  String secName,
                                  String inputType,
                                  BigDecimal nonstandardLimit,
                                  BigDecimal stockLimit,
                                  BigDecimal poLimit,
                                  BigDecimal entrustLimit,
                                  LocalDate syncDate,
                                  LocalDateTime firstAccessDate,
                                  String isRegulatoryReporting,
                                  LocalDateTime regulatoryReportingDate,
                                  String isDurationEvaluate,
                                  LocalDateTime durationEvaluateDate,
                                  String firstAccessDept,
                                  String categoryList,
                                  LocalDate validDate,
                                  LocalDate invalidDate,
                                  String createUser,
                                  LocalDateTime createTime,
                                  String updateUser,
                                  LocalDateTime updateTime) {
    }
}
