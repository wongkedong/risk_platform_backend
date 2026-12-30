package com.jxrisk.app.features.stresstest.result;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jxdatamid.spi.model.AsyncReceipt;
import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.app.platform.config.PlatformDataSource;
import com.jxrisk.app.platform.export.StreamExportWriter;
import com.jxrisk.ext.api.ErrorCode;
import com.jxrisk.ext.api.PageResult;
import com.jxrisk.ext.api.masterdata.MasterDataReadContract;
import com.jxrisk.ext.api.masterdata.PortfolioSummary;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Stress-test result analysis service. All ClickHouse access is read-only through explicit
 * projections in {@link StressResultRepository} and {@link LiquidityRiskRepository};
 * portfolio names/managers are enriched exclusively via {@link MasterDataReadContract}.
 */
@Service
@ConditionalOnProperty(name = "features.stresstest.enabled", havingValue = "true", matchIfMissing = true)
public class StressResultService {

    private static final String EXPORT_FUNCTION_CODE = "STRESSTEST_RESULT_EXPORT";
    private static final String EXPORT_FUNCTION_NAME = "压测结果导出";

    private final StressResultRepository resultRepository;
    private final LiquidityRiskRepository liquidityRiskRepository;
    private final MasterDataReadContract masterDataReadContract;
    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    public StressResultService(StressResultRepository resultRepository,
                               LiquidityRiskRepository liquidityRiskRepository,
                               MasterDataReadContract masterDataReadContract,
                               PlatformDataSource platformDataSource,
                               ObjectMapper objectMapper) {
        this.resultRepository = resultRepository;
        this.liquidityRiskRepository = liquidityRiskRepository;
        this.masterDataReadContract = masterDataReadContract;
        this.jdbc = platformDataSource.jdbcTemplate();
        this.objectMapper = objectMapper;
    }

    public Map<String, Object> portfolios(String testId) {
        String id = requireTestId(testId);
        List<Map<String, Object>> items = new ArrayList<>();
        Set<String> portIds = new LinkedHashSet<>();
        for (Map<String, Object> raw : resultRepository.findPortfolios(id)) {
            Map<String, Object> view = toCamelView(raw);
            items.add(view);
            Object portId = view.get("portId");
            if (portId != null && !String.valueOf(portId).isBlank()) {
                portIds.add(String.valueOf(portId).trim());
            }
        }
        Map<String, PortfolioSummary> summaries = loadPortfolioSummaries(portIds, LocalDate.now());
        BigDecimal totalNetAsset = BigDecimal.ZERO;
        BigDecimal totalPnl = BigDecimal.ZERO;
        BigDecimal worstNavChange = null;
        String worstPortId = null;
        for (Map<String, Object> item : items) {
            Object portId = item.get("portId");
            PortfolioSummary summary = portId == null ? null : summaries.get(String.valueOf(portId).trim());
            if (summary != null) {
                item.put("portfolioName", summary.portName());
                item.put("managerName", summary.managerName());
                item.put("portType", summary.portType());
                item.put("riskLevel", summary.riskLevel());
            } else {
                item.putIfAbsent("portfolioName", null);
                item.putIfAbsent("managerName", null);
            }
            BigDecimal netAsset = decimal(item.get("netAsset"));
            BigDecimal pnl = decimal(item.get("nvFallAmtLight"));
            BigDecimal navChange = decimal(item.get("netValueFallLight"));
            if (netAsset != null) {
                totalNetAsset = totalNetAsset.add(netAsset);
            }
            if (pnl != null) {
                totalPnl = totalPnl.add(pnl);
            }
            if (navChange != null && (worstNavChange == null || navChange.compareTo(worstNavChange) < 0)) {
                worstNavChange = navChange;
                worstPortId = portId == null ? null : String.valueOf(portId);
            }
        }
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("portfolioCount", items.size());
        summary.put("totalNetAsset", totalNetAsset);
        summary.put("totalPnl", totalPnl);
        summary.put("worstPortId", worstPortId);
        summary.put("worstNetValueFallLight", worstNavChange);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("testId", id);
        result.put("items", List.copyOf(items));
        result.put("list", List.copyOf(items));
        result.put("total", (long) items.size());
        result.put("summary", summary);
        return result;
    }

    public PageResult<Map<String, Object>> assets(String testId, String portId, String secId,
                                                  int pageNo, int pageSize) {
        String id = requireTestId(testId);
        int safePage = Math.max(1, pageNo);
        int safeSize = Math.max(1, Math.min(500, pageSize));
        long total = resultRepository.countAssets(id, portId, secId);
        List<Map<String, Object>> items = new ArrayList<>();
        for (Map<String, Object> raw : resultRepository.findAssets(
                id, portId, secId, (safePage - 1) * safeSize, safeSize)) {
            items.add(toCamelView(raw));
        }
        return PageResult.of(items, total, safePage, safeSize);
    }

    public Map<String, Object> explain(String testId, String portId, String indId) {
        String id = requireTestId(testId);
        List<Map<String, Object>> items = new ArrayList<>();
        String calcProc = null;
        String fallbackCalcProc = null;
        for (Map<String, Object> raw : resultRepository.findExplain(id, portId, indId)) {
            Map<String, Object> view = toCamelView(raw);
            items.add(view);
            Object value = view.get("calcProc");
            if (value != null && !String.valueOf(value).isBlank()) {
                if (fallbackCalcProc == null) {
                    fallbackCalcProc = String.valueOf(value);
                }
                if (calcProc == null && "轻".equals(String.valueOf(view.get("level")))) {
                    calcProc = String.valueOf(value);
                }
            }
        }
        if (calcProc == null) {
            calcProc = fallbackCalcProc;
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("testId", id);
        result.put("portId", portId);
        result.put("indId", indId);
        result.put("calcProc", calcProc);
        result.put("items", List.copyOf(items));
        result.put("list", List.copyOf(items));
        result.put("total", (long) items.size());
        return result;
    }

    public PageResult<Map<String, Object>> liquidity(String portId, LocalDate bizDate,
                                                     String penetrateClass, int pageNo, int pageSize) {
        int safePage = Math.max(1, pageNo);
        int safeSize = Math.max(1, Math.min(500, pageSize));
        long total = liquidityRiskRepository.count(portId, bizDate, penetrateClass);
        List<Map<String, Object>> items = new ArrayList<>();
        for (Map<String, Object> raw : liquidityRiskRepository.findPage(
                portId, bizDate, penetrateClass, (safePage - 1) * safeSize, safeSize)) {
            items.add(toCamelView(raw));
        }
        return PageResult.of(items, total, safePage, safeSize);
    }

    public PageResult<Map<String, Object>> dailyResults(String tagId, String tagValue, String tagType,
                                                        String startTime, String endTime,
                                                        int pageNo, int pageSize) {
        int safePage = Math.max(1, pageNo);
        int safeSize = Math.max(1, Math.min(500, pageSize));
        Timestamp start = parseTimestampBound(startTime, false);
        Timestamp end = parseTimestampBound(endTime, true);
        long total = resultRepository.countDailyResults(tagId, tagValue, tagType, start, end);
        List<Map<String, Object>> items = new ArrayList<>();
        for (Map<String, Object> raw : resultRepository.findDailyResults(
                tagId, tagValue, tagType, start, end, (safePage - 1) * safeSize, safeSize)) {
            items.add(toCamelView(raw));
        }
        return PageResult.of(items, total, safePage, safeSize);
    }

    public PageResult<Map<String, Object>> staticResults(String tagId, String tagValue, String tagType,
                                                         int pageNo, int pageSize) {
        int safePage = Math.max(1, pageNo);
        int safeSize = Math.max(1, Math.min(500, pageSize));
        long total = resultRepository.countStaticResults(tagId, tagValue, tagType);
        List<Map<String, Object>> items = new ArrayList<>();
        for (Map<String, Object> raw : resultRepository.findStaticResults(
                tagId, tagValue, tagType, (safePage - 1) * safeSize, safeSize)) {
            items.add(toCamelView(raw));
        }
        return PageResult.of(items, total, safePage, safeSize);
    }

    public AsyncReceipt submitExport(String testId, Map<String, Object> body, String operator) {
        String id = requireTestId(testId);
        Map<String, Object> input = body == null ? Map.of() : body;
        String user = operator == null || operator.isBlank() ? "system" : operator.trim();
        String rawFileType = text(input, "fileType");
        boolean xlsx = rawFileType != null
                && ("XLSX".equalsIgnoreCase(rawFileType) || "XLS".equalsIgnoreCase(rawFileType));
        String fileType = xlsx ? "XLSX" : "CSV";
        String extension = xlsx ? "xlsx" : "csv";
        String exportName = text(input, "exportName");
        if (exportName == null || exportName.isBlank()) {
            exportName = EXPORT_FUNCTION_NAME;
        }

        Map<String, Object> portfolioResult = portfolios(id);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> portfolioItems =
                (List<Map<String, Object>>) portfolioResult.getOrDefault("items", List.of());
        List<Map<String, Object>> assetItems = new ArrayList<>();
        for (Map<String, Object> raw : resultRepository.findAssets(id, null, null, 0, 10_000)) {
            assetItems.add(toCamelView(raw));
        }

        List<String> headers = List.of(
                "recordType", "testId", "portId", "portfolioName", "secId", "code",
                "netAsset", "pnlLight", "navChangeRateLight", "pressNavLight", "duration", "remark");
        List<List<?>> rows = new ArrayList<>();
        for (Map<String, Object> item : portfolioItems) {
            List<Object> row = new ArrayList<>();
            row.add("PORTFOLIO");
            row.add(id);
            row.add(nullToEmpty(item.get("portId")));
            row.add(nullToEmpty(item.get("portfolioName")));
            row.add("");
            row.add("");
            row.add(nullToEmpty(item.get("netAsset")));
            row.add(nullToEmpty(item.get("nvFallAmtLight")));
            row.add(nullToEmpty(item.get("netValueFallLight")));
            row.add(nullToEmpty(item.get("pressNvLight")));
            row.add(nullToEmpty(item.get("avgRemainDuraionCth")));
            row.add(nullToEmpty(item.get("remark")));
            rows.add(row);
        }
        for (Map<String, Object> item : assetItems) {
            List<Object> row = new ArrayList<>();
            row.add("ASSET");
            row.add(id);
            row.add(nullToEmpty(item.get("portId")));
            row.add("");
            row.add(nullToEmpty(item.get("secId")));
            row.add(nullToEmpty(item.get("code")));
            row.add(nullToEmpty(item.get("fullMv")));
            row.add(nullToEmpty(item.get("nvFallAmtLight")));
            row.add(nullToEmpty(item.get("netValueFallLight")));
            row.add(nullToEmpty(item.get("pressNvLight")));
            row.add(nullToEmpty(item.get("mDuration")));
            row.add(nullToEmpty(item.get("remark")));
            rows.add(row);
        }

        String taskId = "stexp-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        String instanceId = "inst-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        Path file;
        try {
            Path dir = Path.of("target", "stresstest-exports");
            Files.createDirectories(dir);
            file = dir.resolve(taskId + "." + extension);
            try (OutputStream out = Files.newOutputStream(file)) {
                if (xlsx) {
                    StreamExportWriter.writeXlsx(out, "压测结果", headers, rows);
                } else {
                    StreamExportWriter.writeCsv(out, headers, rows, true);
                }
            }
        } catch (IOException ex) {
            throw new PlatformException(ErrorCode.SYSTEM_ERROR, "压测结果导出写入失败: " + ex.getMessage(), ex);
        }
        String resultFile = file.toAbsolutePath().toString();
        String storedFileName = sanitizeFileName(exportName) + "." + extension;
        registerExportTask(taskId, user, exportName, fileType, storedFileName, resultFile,
                rows.size(), id);
        return AsyncReceipt.queued(taskId, instanceId, "STRESS_EXPORT", Instant.now());
    }

    private void registerExportTask(String taskId, String operator, String exportName,
                                    String fileType, String fileName, String resultFile,
                                    long totalRows, String testId) {
        Timestamp now = Timestamp.valueOf(LocalDateTime.now());
        String paramsJson = writeJson(Map.of("testId", testId, "exportName", exportName));
        try {
            jdbc.update("INSERT INTO export_task "
                            + "(TASK_ID, FUNCTION_NAME, FUNCTION_CODE, USER_ID, USER_NAME, FILE_TYPE, "
                            + "BUSINESS_PARAMS, VIEW_PARAMS, PARAM_MD5, STATUS, RETRY_COUNT, "
                            + "REUSLT_FILE, FILE_NAME, TOTAL_ROWS, CREATED_TIME, UPDATE_TIME, "
                            + "LOCK_VERSION, DEL_FLAG) "
                            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    taskId, exportName, EXPORT_FUNCTION_CODE, operator, operator, fileType,
                    paramsJson, paramsJson, "0", "QUEUED", 0,
                    resultFile, fileName, totalRows, now, now, 0, 0);
        } catch (RuntimeException ignored) {
            // export_task table is optional outside the full download-center schema.
        }
        try {
            jdbc.update("INSERT INTO user_download_task "
                            + "(REQUEST_ID, USER_ID, FILE_NAME, FILE_DATA_SIZE, TOTAL_DATA_SIZE, "
                            + "CURRENT_PROGRESS, STATUS, CREATE_USER, CREATE_TIME, UPDATE_USER, UPDATE_TIME) "
                            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    taskId, operator, fileName, 0, totalRows, BigDecimal.ZERO, "queued",
                    operator, now, operator, now);
        } catch (RuntimeException ignored) {
            // user_download_task is optional outside the full download-center schema.
        }
    }

    // ------------------------------------------------------------------ helpers

    private Map<String, PortfolioSummary> loadPortfolioSummaries(Collection<String> portIds, LocalDate bizDate) {
        if (portIds == null || portIds.isEmpty()) {
            return Map.of();
        }
        try {
            List<PortfolioSummary> summaries = masterDataReadContract.findPortfoliosByIds(portIds, bizDate);
            Map<String, PortfolioSummary> byId = new LinkedHashMap<>();
            if (summaries != null) {
                for (PortfolioSummary summary : summaries) {
                    if (summary != null && summary.portId() != null) {
                        byId.put(summary.portId().trim(), summary);
                    }
                }
            }
            return byId;
        } catch (RuntimeException ex) {
            return Map.of();
        }
    }

    private static String requireTestId(String testId) {
        if (testId == null || testId.isBlank()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "压测任务标识 testId 不能为空");
        }
        return testId.trim();
    }

    private static Timestamp parseTimestampBound(String raw, boolean endOfDay) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String value = raw.trim();
        try {
            if (value.length() <= 10) {
                LocalDate date = LocalDate.parse(value);
                LocalDateTime dateTime = endOfDay
                        ? date.atTime(LocalTime.of(23, 59, 59))
                        : date.atStartOfDay();
                return Timestamp.valueOf(dateTime);
            }
            String normalized = value.replace('T', ' ');
            if (normalized.length() == 16) {
                normalized = normalized + ":00";
            }
            return Timestamp.valueOf(LocalDateTime.parse(normalized.replace(' ', 'T')));
        } catch (RuntimeException ex) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "时间格式非法: " + raw);
        }
    }

    private static Map<String, Object> toCamelView(Map<String, Object> raw) {
        Map<String, Object> view = new LinkedHashMap<>();
        if (raw == null) {
            return view;
        }
        for (Map.Entry<String, Object> entry : raw.entrySet()) {
            String key = entry.getKey();
            String camel = toCamel(key == null ? "" : key);
            view.put(camel, normalizeValue(entry.getValue()));
        }
        return view;
    }

    private static Object normalizeValue(Object value) {
        if (value instanceof Timestamp timestamp) {
            return timestamp.toLocalDateTime().toString();
        }
        if (value instanceof Date date) {
            return date.toLocalDate().toString();
        }
        if (value instanceof LocalDateTime dateTime) {
            return dateTime.toString();
        }
        return value;
    }

    private static String toCamel(String key) {
        String lower = key.toLowerCase(Locale.ROOT);
        StringBuilder builder = new StringBuilder();
        boolean upperNext = false;
        for (int i = 0; i < lower.length(); i++) {
            char c = lower.charAt(i);
            if (c == '_') {
                upperNext = true;
                continue;
            }
            builder.append(upperNext ? Character.toUpperCase(c) : c);
            upperNext = false;
        }
        return builder.toString();
    }

    private static BigDecimal decimal(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof BigDecimal decimal) {
            return decimal;
        }
        try {
            return new BigDecimal(String.valueOf(value).trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static String text(Map<String, Object> map, String key) {
        if (map == null) {
            return null;
        }
        Object value = map.get(key);
        if (value == null) {
            String lower = key.toLowerCase(Locale.ROOT);
            for (Map.Entry<String, Object> entry : map.entrySet()) {
                if (entry.getKey() != null && entry.getKey().toLowerCase(Locale.ROOT).equals(lower)) {
                    value = entry.getValue();
                    break;
                }
            }
        }
        if (value == null) {
            return null;
        }
        String text = String.valueOf(value).trim();
        return text.isEmpty() ? null : text;
    }

    private static Object nullToEmpty(Object value) {
        return value == null ? "" : value;
    }

    private static String sanitizeFileName(String name) {
        if (name == null || name.isBlank()) {
            return EXPORT_FUNCTION_NAME;
        }
        String cleaned = name.replaceAll("[\\\\/:*?\"<>|]", "_").trim();
        return cleaned.isEmpty() ? EXPORT_FUNCTION_NAME : cleaned;
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value == null ? Map.of() : value);
        } catch (IOException ex) {
            return "{}";
        }
    }
}
