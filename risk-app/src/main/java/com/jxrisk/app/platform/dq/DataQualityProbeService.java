package com.jxrisk.app.platform.dq;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jxrisk.app.platform.auth.CurrentUserContext;
import com.jxrisk.app.platform.bizdate.BizDateRepository;
import com.jxrisk.app.platform.config.PlatformDataSource;
import com.jxrisk.app.platform.config.ClickHouseDataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Standard inbound data quality probe service providing four out-of-the-box financial
 * rules: missing valuation, duplicate primary key, key-column null-rate spike and twin
 * platform-date consistency. Results are persisted into {@code sys_dq_run_log}.
 */
@Service
@EnableScheduling
public class DataQualityProbeService {

    public static final String STATUS_PASSED = "PASSED";
    public static final String STATUS_FAILED = "FAILED";
    public static final String TRIGGER_MANUAL = "MANUAL";
    public static final String TRIGGER_SCHEDULED = "SCHEDULED";

    public static final String RULE_MISSING_VALUATION = "MISSING_VALUATION";
    public static final String RULE_DUPLICATE_PK = "DUPLICATE_PRIMARY_KEY";
    public static final String RULE_NULL_RATE_SPIKE = "NULL_RATE_SPIKE";
    public static final String RULE_DATE_CONSISTENCY = "PLATFORM_DATE_CONSISTENCY";

    private static final Logger log = LoggerFactory.getLogger(DataQualityProbeService.class);
    private static final Pattern IDENTIFIER = Pattern.compile("^[A-Za-z_][A-Za-z0-9_]*$");

    private final DataQualityRuleRepository ruleRepository;
    private final BizDateRepository bizDateRepository;
    private final JdbcTemplate mysqlJdbc;
    private final ObjectMapper objectMapper;
    private final ApplicationContext applicationContext;

    public DataQualityProbeService(DataQualityRuleRepository ruleRepository,
                                   BizDateRepository bizDateRepository,
                                   PlatformDataSource platformDataSource,
                                   ObjectMapper objectMapper,
                                   ApplicationContext applicationContext) {
        this.ruleRepository = ruleRepository;
        this.bizDateRepository = bizDateRepository;
        this.mysqlJdbc = platformDataSource.jdbcTemplate();
        this.objectMapper = objectMapper;
        this.applicationContext = applicationContext;
    }

    public List<DataQualityRuleRepository.DataQualityRule> listRules() {
        ruleRepository.ensureBuiltInRules();
        return ruleRepository.listRules();
    }

    public Map<String, Object> runAll(LocalDate requestedBizDate, String triggerType, String operator) {
        ruleRepository.ensureBuiltInRules();
        LocalDate bizDate = requestedBizDate != null ? requestedBizDate : resolveCurrentBizDate();
        String normalizedTrigger = triggerType == null || triggerType.isBlank()
                ? TRIGGER_MANUAL : triggerType.trim().toUpperCase(Locale.ROOT);
        String runBy = operator == null || operator.isBlank() ? "system" : operator.trim();
        String runId = UUID.randomUUID().toString().replace("-", "");
        LocalDateTime runStartedAt = LocalDateTime.now();

        List<DataQualityRuleRepository.DataQualityRule> rules = ruleRepository.listEnabledRules();
        List<Map<String, Object>> resultRows = new ArrayList<>();
        int failedRules = 0;
        for (DataQualityRuleRepository.DataQualityRule rule : rules) {
            Map<String, Object> detail = new LinkedHashMap<>();
            LocalDateTime startedAt = LocalDateTime.now();
            String status;
            long checkedCount;
            long failedCount;
            try {
                ProbeOutcome outcome = evaluate(rule, bizDate, detail);
                status = outcome.failedCount() > 0 ? STATUS_FAILED : STATUS_PASSED;
                checkedCount = outcome.checkedCount();
                failedCount = outcome.failedCount();
            } catch (RuntimeException ex) {
                status = STATUS_FAILED;
                checkedCount = 0L;
                failedCount = 1L;
                detail.put("error", ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage());
            }
            LocalDateTime finishedAt = LocalDateTime.now();
            long durationMs = java.time.Duration.between(startedAt, finishedAt).toMillis();
            if (STATUS_FAILED.equals(status)) {
                failedRules++;
            }
            String detailJson = writeJson(detail);
            DataQualityRuleRepository.DqRunLog logRow = new DataQualityRuleRepository.DqRunLog(
                    null, runId, rule.id(), rule.ruleCode(), rule.ruleName(), rule.ruleType(),
                    bizDate, status, checkedCount, failedCount, detailJson, durationMs,
                    normalizedTrigger, runBy, startedAt, finishedAt);
            ruleRepository.insertRunLog(logRow);

            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", rule.id());
            row.put("ruleCode", rule.ruleCode());
            row.put("ruleName", rule.ruleName());
            row.put("ruleType", rule.ruleType());
            row.put("severity", rule.severity());
            row.put("status", status);
            row.put("checkedCount", checkedCount);
            row.put("failedCount", failedCount);
            row.put("durationMs", durationMs);
            row.put("detail", detail);
            resultRows.add(row);
        }

        LocalDateTime runFinishedAt = LocalDateTime.now();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("runId", runId);
        result.put("bizDate", bizDate.toString());
        result.put("triggerType", normalizedTrigger);
        String overallStatus = failedRules > 0 ? STATUS_FAILED : STATUS_PASSED;
        result.put("status", overallStatus);
        result.put("overallStatus", overallStatus);
        result.put("totalRules", rules.size());
        result.put("passedRules", rules.size() - failedRules);
        result.put("failedRules", failedRules);
        result.put("runBy", runBy);
        result.put("startedAt", runStartedAt.toString());
        result.put("finishedAt", runFinishedAt.toString());
        result.put("rules", resultRows);
        return result;
    }

    public Map<String, Object> latestRun() {
        Optional<DataQualityRuleRepository.LatestRunRows> latest = ruleRepository.findLatestRun();
        if (latest.isEmpty()) {
            Map<String, Object> empty = new LinkedHashMap<>();
            empty.put("runId", null);
            empty.put("status", STATUS_PASSED);
            empty.put("overallStatus", STATUS_PASSED);
            empty.put("totalRules", 0);
            empty.put("passedRules", 0);
            empty.put("failedRules", 0);
            empty.put("rules", List.of());
            return empty;
        }
        DataQualityRuleRepository.LatestRunRows rows = latest.get();
        List<Map<String, Object>> resultRows = new ArrayList<>();
        int failed = 0;
        for (DataQualityRuleRepository.DqRunLog row : rows.rows()) {
            if (STATUS_FAILED.equals(row.status())) {
                failed++;
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", row.id());
            item.put("ruleCode", row.ruleCode());
            item.put("ruleName", row.ruleName());
            item.put("ruleType", row.ruleType());
            item.put("status", row.status());
            item.put("checkedCount", row.checkedCount());
            item.put("failedCount", row.failedCount());
            item.put("durationMs", row.durationMs());
            item.put("detail", readJson(row.detailJson()));
            resultRows.add(item);
        }
        DataQualityRuleRepository.DqRunLog first = rows.rows().get(0);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("runId", rows.runId());
        result.put("bizDate", first.bizDate() == null ? null : first.bizDate().toString());
        result.put("triggerType", first.triggerType());
        String overallStatus = failed > 0 ? STATUS_FAILED : STATUS_PASSED;
        result.put("status", overallStatus);
        result.put("overallStatus", overallStatus);
        result.put("totalRules", rows.rows().size());
        result.put("passedRules", rows.rows().size() - failed);
        result.put("failedRules", failed);
        result.put("runBy", first.runBy());
        result.put("startedAt", first.startedAt() == null ? null : first.startedAt().toString());
        result.put("finishedAt", first.finishedAt() == null ? null : first.finishedAt().toString());
        result.put("rules", resultRows);
        return result;
    }

    @Scheduled(cron = "${platform.dq.cron:0 0 1 * * ?}")
    public void scheduledDailyInspection() {
        try {
            runAll(null, TRIGGER_SCHEDULED, "system");
        } catch (RuntimeException ex) {
            log.warn("Scheduled data quality inspection failed: {}", ex.getMessage());
        }
    }

    private LocalDate resolveCurrentBizDate() {
        Optional<LocalDate> sysDate = bizDateRepository.findSysDate();
        if (sysDate.isPresent()) {
            return sysDate.get();
        }
        Optional<LocalDate> jxuDate = bizDateRepository.findJxuSysDate();
        return jxuDate.orElseGet(LocalDate::now);
    }

    private ProbeOutcome evaluate(DataQualityRuleRepository.DataQualityRule rule, LocalDate bizDate,
                                  Map<String, Object> detail) {
        JsonNode params = readJson(rule.paramsJson());
        String ruleType = rule.ruleType() == null ? "" : rule.ruleType().trim().toUpperCase(Locale.ROOT);
        return switch (ruleType) {
            case RULE_MISSING_VALUATION -> probeMissingValuation(rule, params, bizDate, detail);
            case RULE_DUPLICATE_PK -> probeDuplicatePrimaryKey(rule, params, bizDate, detail);
            case RULE_NULL_RATE_SPIKE -> probeNullRateSpike(rule, params, bizDate, detail);
            case RULE_DATE_CONSISTENCY -> probePlatformDateConsistency(detail);
            default -> throw new IllegalStateException("不支持的数据质量规则类型: " + rule.ruleType());
        };
    }

    private ProbeOutcome probeMissingValuation(DataQualityRuleRepository.DataQualityRule rule,
                                               JsonNode params, LocalDate bizDate, Map<String, Object> detail) {
        String valuationTable = identifier(text(params, "valuationTable",
                rule.targetTable() == null || rule.targetTable().isBlank() ? "dwd_val_detail" : rule.targetTable()), "估值表名");
        String portfolioTable = identifier(text(params, "portfolioTable", "dwd_ptl_info"), "组合表名");
        String dateColumn = identifier(text(params, "dateColumn", "VALID_DATE"), "日期列");
        String portfolioIdColumn = identifier(text(params, "portfolioIdColumn", "PORT_ID"), "组合代码列");
        JdbcTemplate ckJdbc = clickHouseJdbc();

        List<String> activePortfolios = ckJdbc.query(
                "SELECT DISTINCT " + portfolioIdColumn + " FROM " + portfolioTable
                        + " WHERE _sign = 1 AND START_DATE <= ? AND (END_DATE IS NULL OR END_DATE >= ?)"
                        + " ORDER BY " + portfolioIdColumn,
                (rs, rowNum) -> rs.getString(1),
                Date.valueOf(bizDate), Date.valueOf(bizDate));
        List<String> valuedPortfolios = ckJdbc.query(
                "SELECT DISTINCT " + portfolioIdColumn + " FROM " + valuationTable
                        + " WHERE " + dateColumn + " = ? AND _sign = 1",
                (rs, rowNum) -> rs.getString(1), Date.valueOf(bizDate));
        List<String> missing = new ArrayList<>();
        for (String portfolio : activePortfolios) {
            if (portfolio != null && !valuedPortfolios.contains(portfolio)) {
                missing.add(portfolio);
            }
        }
        detail.put("bizDate", bizDate.toString());
        detail.put("activePortfolioCount", activePortfolios.size());
        detail.put("valuedPortfolioCount", valuedPortfolios.size());
        detail.put("missingPortfolios", missing);
        detail.put("message", missing.isEmpty() ? "活跃组合均有当日估值"
                : "缺少当日估值的活跃组合: " + String.join(",", missing));
        return new ProbeOutcome(activePortfolios.size(), missing.size());
    }

    private ProbeOutcome probeDuplicatePrimaryKey(DataQualityRuleRepository.DataQualityRule rule,
                                                  JsonNode params, LocalDate bizDate, Map<String, Object> detail) {
        String table = identifier(rule.targetTable() == null || rule.targetTable().isBlank()
                ? "dwd_val_detail" : rule.targetTable(), "目标表名");
        String dateColumn = identifier(text(params, "dateColumn", "VALID_DATE"), "日期列");
        List<String> keyColumns = keyColumns(params, rule.targetColumn(),
                List.of("SEC_ID", "PORT_ID", dateColumn));
        String keyProjection = String.join(", ", keyColumns);
        JdbcTemplate ckJdbc = clickHouseJdbc();
        List<Map<String, Object>> duplicates = ckJdbc.query(
                "SELECT " + keyProjection + ", COUNT(*) AS DUP_COUNT FROM " + table
                        + " WHERE " + dateColumn + " = ? AND _sign = 1 GROUP BY " + keyProjection
                        + " HAVING COUNT(*) > 1",
                (rs, rowNum) -> {
                    Map<String, Object> group = new LinkedHashMap<>();
                    for (String column : keyColumns) {
                        group.put(column, rs.getString(column));
                    }
                    group.put("count", rs.getLong("DUP_COUNT"));
                    return group;
                },
                Date.valueOf(bizDate));
        detail.put("bizDate", bizDate.toString());
        detail.put("keyColumns", keyColumns);
        detail.put("duplicateGroups", duplicates);
        detail.put("message", duplicates.isEmpty() ? "主键无重复"
                : "检测到主键重复分组数: " + duplicates.size());
        return new ProbeOutcome(0L, duplicates.size());
    }

    private ProbeOutcome probeNullRateSpike(DataQualityRuleRepository.DataQualityRule rule,
                                           JsonNode params, LocalDate bizDate, Map<String, Object> detail) {
        String table = identifier(rule.targetTable() == null || rule.targetTable().isBlank()
                ? "dwd_val_detail" : rule.targetTable(), "目标表名");
        String dateColumn = identifier(text(params, "dateColumn", "VALID_DATE"), "日期列");
        List<String> columns = keyColumns(params, rule.targetColumn(),
                List.of("SEC_ID", "PORT_ID", "FULL_MV"));
        BigDecimal deltaLimit = decimalParam(params, "spikeDelta",
                rule.threshold() == null ? new BigDecimal("0.10") : rule.threshold());
        BigDecimal minRate = decimalParam(params, "minRate", new BigDecimal("0.05"));
        JdbcTemplate ckJdbc = clickHouseJdbc();

        LocalDate previousDate = findPreviousDate(ckJdbc, table, dateColumn, bizDate);
        long currentTotal = countRows(ckJdbc, table, dateColumn, bizDate);
        long previousTotal = previousDate == null ? 0L : countRows(ckJdbc, table, dateColumn, previousDate);
        List<Map<String, Object>> spikeColumns = new ArrayList<>();
        Map<String, Object> rates = new LinkedHashMap<>();
        for (String column : columns) {
            long currentNulls = countNulls(ckJdbc, table, dateColumn, column, bizDate);
            long previousNulls = previousDate == null ? 0L
                    : countNulls(ckJdbc, table, dateColumn, column, previousDate);
            BigDecimal currentRate = ratio(currentNulls, currentTotal);
            BigDecimal previousRate = ratio(previousNulls, previousTotal);
            BigDecimal delta = currentRate.subtract(previousRate);
            Map<String, Object> rateInfo = new LinkedHashMap<>();
            rateInfo.put("currentRate", currentRate);
            rateInfo.put("previousRate", previousRate);
            rateInfo.put("delta", delta);
            rates.put(column, rateInfo);
            boolean spiked = currentRate.compareTo(minRate) > 0 && delta.compareTo(deltaLimit) > 0;
            if (spiked) {
                Map<String, Object> spike = new LinkedHashMap<>();
                spike.put("column", column);
                spike.put("currentRate", currentRate);
                spike.put("previousRate", previousRate);
                spike.put("delta", delta);
                spike.put("deltaLimit", deltaLimit);
                spikeColumns.add(spike);
            }
        }
        detail.put("bizDate", bizDate.toString());
        detail.put("previousDate", previousDate == null ? null : previousDate.toString());
        detail.put("currentTotal", currentTotal);
        detail.put("previousTotal", previousTotal);
        detail.put("rates", rates);
        detail.put("spikeColumns", spikeColumns);
        detail.put("message", spikeColumns.isEmpty() ? "关键列空值率未突增"
                : "关键列空值率突增: " + spikeColumns.size());
        return new ProbeOutcome(columns.size(), spikeColumns.size());
    }

    private ProbeOutcome probePlatformDateConsistency(Map<String, Object> detail) {
        Optional<LocalDate> sysDate = bizDateRepository.findSysDate();
        Optional<LocalDate> jxuDate = bizDateRepository.findJxuSysDate();
        detail.put("sysDate", sysDate.map(LocalDate::toString).orElse(null));
        detail.put("jxuSysDate", jxuDate.map(LocalDate::toString).orElse(null));
        boolean consistent = sysDate.isPresent() && jxuDate.isPresent() && sysDate.get().equals(jxuDate.get());
        detail.put("message", consistent ? "双平台日一致"
                : "双平台日不一致: sys_date=" + sysDate.map(LocalDate::toString).orElse("null")
                + ", jxu_sys_date=" + jxuDate.map(LocalDate::toString).orElse("null"));
        return new ProbeOutcome(2L, consistent ? 0L : 1L);
    }

    private static LocalDate findPreviousDate(JdbcTemplate jdbc, String table, String dateColumn,
                                              LocalDate bizDate) {
        List<LocalDate> dates = jdbc.query(
                "SELECT MAX(" + dateColumn + ") AS PREV_DATE FROM " + table
                        + " WHERE " + dateColumn + " < ? AND _sign = 1",
                (rs, rowNum) -> {
                    Date value = rs.getDate("PREV_DATE");
                    return value == null ? null : value.toLocalDate();
                },
                Date.valueOf(bizDate));
        return dates.isEmpty() ? null : dates.get(0);
    }

    private static long countRows(JdbcTemplate jdbc, String table, String dateColumn, LocalDate bizDate) {
        Long count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM " + table + " WHERE " + dateColumn + " = ? AND _sign = 1",
                Long.class, Date.valueOf(bizDate));
        return count == null ? 0L : count;
    }

    private static long countNulls(JdbcTemplate jdbc, String table, String dateColumn,
                                   String nullColumn, LocalDate bizDate) {
        Long count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM " + table + " WHERE " + dateColumn + " = ? AND _sign = 1"
                        + " AND " + nullColumn + " IS NULL",
                Long.class, Date.valueOf(bizDate));
        return count == null ? 0L : count;
    }

    private static BigDecimal ratio(long numerator, long denominator) {
        if (denominator <= 0) {
            return BigDecimal.ZERO.setScale(6, RoundingMode.HALF_UP);
        }
        return BigDecimal.valueOf(numerator)
                .divide(BigDecimal.valueOf(denominator), 6, RoundingMode.HALF_UP);
    }

    private JdbcTemplate clickHouseJdbc() {
        if (applicationContext.containsBean(ClickHouseDataSource.JDBC_TEMPLATE_BEAN)) {
            Object bean = applicationContext.getBean(ClickHouseDataSource.JDBC_TEMPLATE_BEAN);
            if (bean instanceof JdbcTemplate template) {
                return template;
            }
        }
        return mysqlJdbc;
    }

    private JsonNode readJson(String json) {
        if (json == null || json.isBlank()) {
            return objectMapper.createObjectNode();
        }
        try {
            JsonNode node = objectMapper.readTree(json);
            return node == null ? objectMapper.createObjectNode() : node;
        } catch (Exception ex) {
            return objectMapper.createObjectNode();
        }
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value == null ? Map.of() : value);
        } catch (Exception ex) {
            return "{}";
        }
    }

    private static String text(JsonNode params, String field, String defaultValue) {
        if (params != null && params.hasNonNull(field)) {
            String value = params.get(field).asText();
            if (!value.isBlank()) {
                return value.trim();
            }
        }
        return defaultValue;
    }

    private static List<String> keyColumns(JsonNode params, String targetColumn, List<String> defaults) {
        List<String> result = new ArrayList<>();
        if (params != null && params.has("keyColumns") && params.get("keyColumns").isArray()) {
            for (JsonNode node : params.get("keyColumns")) {
                String column = node.asText();
                if (column != null && !column.isBlank()) {
                    result.add(identifier(column, "主键列"));
                }
            }
        } else if (params != null && params.has("columns") && params.get("columns").isArray()) {
            for (JsonNode node : params.get("columns")) {
                String column = node.asText();
                if (column != null && !column.isBlank()) {
                    result.add(identifier(column, "检测列"));
                }
            }
        }
        if (result.isEmpty() && targetColumn != null && !targetColumn.isBlank()) {
            for (String part : targetColumn.split(",")) {
                if (!part.isBlank()) {
                    result.add(identifier(part.trim(), "目标列"));
                }
            }
        }
        if (result.isEmpty()) {
            for (String fallback : defaults) {
                result.add(identifier(fallback, "默认列"));
            }
        }
        return result;
    }

    private static BigDecimal decimalParam(JsonNode params, String field, BigDecimal defaultValue) {
        if (params != null && params.hasNonNull(field)) {
            try {
                return new BigDecimal(params.get(field).asText());
            } catch (NumberFormatException ignored) {
                return defaultValue;
            }
        }
        return defaultValue;
    }

    private static String identifier(String raw, String label) {
        if (raw == null || !IDENTIFIER.matcher(raw.trim()).matches()) {
            throw new IllegalArgumentException(label + "非法: " + raw);
        }
        return raw.trim();
    }

    private record ProbeOutcome(long checkedCount, long failedCount) {
    }
}
