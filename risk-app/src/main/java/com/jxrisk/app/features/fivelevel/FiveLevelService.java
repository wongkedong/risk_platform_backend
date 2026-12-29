package com.jxrisk.app.features.fivelevel;

import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.app.platform.dict.UnifiedDictRepository;
import com.jxrisk.app.platform.dict.UnifiedDictService;
import com.jxrisk.app.platform.event.DomainEventPublisher;
import com.jxrisk.app.platform.export.StreamExportWriter;
import com.jxrisk.ext.api.DomainEvent;
import com.jxrisk.ext.api.ErrorCode;
import com.jxrisk.ext.api.PageResult;
import com.jxrisk.ext.api.masterdata.MasterDataAssetCommand;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Five-level classification service. Preserves historical {@code FUND_SORCE} naming,
 * writes confirmation snapshots to {@code tag_five_classify_his} and
 * {@code tag_five_classify_his_temp}, uses {@link UnifiedDictService} for dictionaries,
 * writes asset attributes only through {@link MasterDataAssetCommand}, and publishes
 * {@code EVENT_FIVELEVEL_CHANGED} after commit for external risk push extensions.
 */
@Service
@ConditionalOnProperty(name = "features.fivelevel.enabled", havingValue = "true", matchIfMissing = true)
public class FiveLevelService {

    private static final String TENANT_ID = "default";
    private static final DateTimeFormatter BATCH_DATE_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final Set<String> CONTROL_KEYS = Set.of(
            "ITEMS", "BIZ_DATE", "ASSET_RISK_LVL_CODE", "OPERATOR",
            "BATCHDATEPARAM", "ASSETRISKLVLCODE");

    private final FiveLevelRepository repository;
    private final MasterDataAssetCommand masterDataAssetCommand;
    private final UnifiedDictService unifiedDictService;
    private final DomainEventPublisher domainEventPublisher;

    public FiveLevelService(FiveLevelRepository repository,
                            MasterDataAssetCommand masterDataAssetCommand,
                            UnifiedDictService unifiedDictService,
                            DomainEventPublisher domainEventPublisher) {
        this.repository = repository;
        this.masterDataAssetCommand = masterDataAssetCommand;
        this.unifiedDictService = unifiedDictService;
        this.domainEventPublisher = domainEventPublisher;
    }

    public PageResult<Map<String, Object>> listClassifications(FiveLevelRepository.ClassifyFilter filter,
                                                               int pageNo, int pageSize) {
        int safePage = Math.max(1, pageNo);
        int safeSize = Math.max(1, Math.min(500, pageSize));
        long total = repository.countClassify(filter);
        List<Map<String, Object>> items = new ArrayList<>();
        for (Map<String, Object> row : repository.findClassifyPage(
                filter, (safePage - 1) * safeSize, safeSize)) {
            items.add(toView(row));
        }
        return PageResult.of(items, total, safePage, safeSize);
    }

    public List<Map<String, Object>> history(FiveLevelRepository.HistoryFilter filter) {
        List<Map<String, Object>> items = new ArrayList<>();
        for (Map<String, Object> row : repository.findHistoryPage(filter, 0, 1000)) {
            items.add(toView(row));
        }
        return List.copyOf(items);
    }

    public List<Map<String, Object>> logs(FiveLevelRepository.RiskLogFilter filter) {
        List<Map<String, Object>> items = new ArrayList<>();
        for (Map<String, Object> row : repository.findRiskLogPage(filter, 0, 1000)) {
            items.add(toView(row));
        }
        return List.copyOf(items);
    }

    @Transactional
    public Map<String, Object> confirm(String secId, Map<String, Object> payload, String operator) {
        String normalizedSecId = requireText(secId, "资产代码不能为空");
        Map<String, Object> input = payload == null ? new LinkedHashMap<>() : new LinkedHashMap<>(payload);
        input.put("secId", normalizedSecId);
        String batchDate = firstNonBlank(text(input, "batchDate"), null);
        Map<String, Object> result = confirmOne(input, batchDate, operator);
        publishChanged(List.of(normalizedSecId), text(result, "batchDate"), 1, "CONFIRM", operator);
        return result;
    }

    @Transactional
    public Map<String, Object> batchConfirm(List<Map<String, Object>> items, String batchDate,
                                            String operator) {
        if (items == null || items.isEmpty()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "批量确认明细不能为空");
        }
        String effectiveBatch = firstNonBlank(batchDate, LocalDate.now().format(BATCH_DATE_FORMAT));
        List<String> secIds = new ArrayList<>();
        List<Map<String, Object>> results = new ArrayList<>();
        for (Map<String, Object> item : items) {
            if (item == null) {
                continue;
            }
            String secId = requireText(text(item, "secId"), "资产代码不能为空");
            Map<String, Object> input = new LinkedHashMap<>(item);
            input.put("secId", secId);
            Map<String, Object> row = confirmOne(input, effectiveBatch, operator);
            results.add(toView(row));
            secIds.add(secId);
        }
        if (secIds.isEmpty()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "批量确认明细不能为空");
        }
        publishChanged(secIds, effectiveBatch, secIds.size(), "BATCH_CONFIRM", operator);
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("confirmedCount", secIds.size());
        summary.put("secIds", secIds);
        summary.put("batchDate", effectiveBatch);
        summary.put("items", results);
        return summary;
    }

    private Map<String, Object> confirmOne(Map<String, Object> input, String batchDateParam,
                                           String operator) {
        String secId = requireText(text(input, "secId"), "资产代码不能为空");
        String fundSource = text(input, "fundSource");
        String acctType = text(input, "acctType");
        String assetManDept = text(input, "assetManDept");
        Map<String, Object> existing = repository.findClassifyRow(secId, fundSource, acctType, assetManDept);
        Map<String, Object> payloadColumns = normalizeColumns(input);
        Map<String, Object> row = existing == null ? new LinkedHashMap<>() : new LinkedHashMap<>(existing);
        row.put("SEC_ID", secId);
        for (Map.Entry<String, Object> entry : payloadColumns.entrySet()) {
            if (!CONTROL_KEYS.contains(entry.getKey())) {
                row.put(entry.getKey(), entry.getValue());
            }
        }
        ensureKeyColumn(row, "FUND_SORCE");
        ensureKeyColumn(row, "ACCT_TYPE");
        ensureKeyColumn(row, "ASSET_MAN_DEPT");
        String periodReviewRes = text(row, "periodReviewRes");
        if (periodReviewRes == null || periodReviewRes.isBlank()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "复核结果不能为空");
        }
        Timestamp now = Timestamp.valueOf(LocalDateTime.now());
        row.putIfAbsent("CREATE_TIME", now);
        row.put("UPDATE_TIME", now);
        if (text(row, "periodReviewTime") == null || !payloadColumns.containsKey("PERIOD_REVIEW_TIME")) {
            row.put("PERIOD_REVIEW_TIME", now);
        }
        String batchDate = firstNonBlank(batchDateParam,
                text(row, "batchDate"));
        if (batchDate == null) {
            batchDate = LocalDate.now().format(BATCH_DATE_FORMAT);
        }
        row.put("BATCH_DATE", batchDate);
        repository.writeClassify(row, existing != null);

        Map<String, Object> historyRow = new LinkedHashMap<>(row);
        historyRow.put("BATCH_DATE", batchDate);
        historyRow.put("CLASS_NEWEAST", firstNonBlank(text(historyRow, "classNeweast"), "1"));
        historyRow.put("CREATE_USER", firstNonBlank(text(historyRow, "createUser"), normalizedOperator(operator)));
        historyRow.put("UPDATE_USER", normalizedOperator(operator));
        historyRow.put("INPUT_TYPE", firstNonBlank(text(historyRow, "inputType"), "MANUAL"));
        repository.insertHistorySnapshot(FiveLevelRepository.TABLE_CLASSIFY_HIS, historyRow);
        repository.insertHistorySnapshot(FiveLevelRepository.TABLE_CLASSIFY_TEMP, historyRow);

        LocalDate bizDate = parseDate(firstNonBlank(text(input, "bizDate"), text(row, "typeDate")));
        String assetRiskLvlCode = firstNonBlank(text(input, "assetRiskLvlCode"), periodReviewRes);
        masterDataAssetCommand.updateFiveLevelAttributes(
                new MasterDataAssetCommand.FiveLevelAttributes(
                        secId, bizDate == null ? LocalDate.now() : bizDate,
                        periodReviewRes, assetRiskLvlCode, normalizedOperator(operator)));

        Map<String, Object> view = toView(row);
        view.put("batchDate", batchDate);
        return view;
    }

    private void publishChanged(List<String> secIds, String batchDate,
                                int count, String operation, String operator) {
        String bizDate = batchDate == null || batchDate.isBlank()
                ? LocalDate.now().toString() : batchDate;
        List<String> tables = List.of(
                FiveLevelRepository.TABLE_CLASSIFY,
                FiveLevelRepository.TABLE_CLASSIFY_HIS,
                FiveLevelRepository.TABLE_CLASSIFY_TEMP);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("operation", operation);
        payload.put("operatorId", normalizedOperator(operator));
        payload.put("secIds", secIds);
        payload.put("count", count);
        payload.put("batchDate", batchDate);
        payload.put("fundSource", "FUND_SORCE");
        payload.put("affectedResources", tables);
        payload.put("affectedBizDates", List.of(bizDate));
        domainEventPublisher.publishAfterCommit(new DomainEvent(
                UUID.randomUUID().toString().replace("-", ""),
                DomainEvent.EVENT_FIVELEVEL_CHANGED,
                "FIVELEVEL",
                DomainEvent.STATE_SUCCEEDED,
                TENANT_ID,
                bizDate,
                tables,
                tables,
                tables,
                Instant.now(),
                payload));
    }

    @Transactional
    public Map<String, Object> saveRiskLog(Map<String, Object> payload, String operator) {
        if (payload == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "风险日志不能为空");
        }
        Map<String, Object> columns = normalizeColumns(payload);
        String secId = firstNonBlank(text(columns, "secId"), null);
        if (secId == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "资产代码不能为空");
        }
        Timestamp now = Timestamp.valueOf(LocalDateTime.now());
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("SEC_ID", secId);
        for (Map.Entry<String, Object> entry : columns.entrySet()) {
            if (!CONTROL_KEYS.contains(entry.getKey())) {
                row.put(entry.getKey(), entry.getValue());
            }
        }
        if (!(row.get("COMMENT_TIME") instanceof Timestamp)) {
            Object commentTime = row.get("COMMENT_TIME");
            Timestamp parsed = parseTimestamp(commentTime);
            row.put("COMMENT_TIME", parsed == null ? now : parsed);
        }
        if (!(row.get("OPINION_TIME") instanceof Timestamp)) {
            Timestamp parsed = parseTimestamp(row.get("OPINION_TIME"));
            if (parsed != null) {
                row.put("OPINION_TIME", parsed);
            }
        }
        row.putIfAbsent("CREATE_TIME", now);
        row.put("UPDATE_TIME", now);
        repository.insertRiskLog(row);
        return toView(row);
    }

    public Map<String, Object> submitExport(Map<String, Object> payload, String operator) {
        Map<String, Object> input = payload == null ? Map.of() : payload;
        FiveLevelRepository.ClassifyFilter filter = new FiveLevelRepository.ClassifyFilter(
                text(input, "secId"), text(input, "fundSource"), text(input, "acctType"),
                text(input, "assetManDept"), text(input, "periodReviewRes"),
                text(input, "typeStatus"), text(input, "batchDate"));
        List<Map<String, Object>> rows = repository.findClassifyPage(filter, 0, 1000);
        String taskId = "flf-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        List<String> headers = List.of("secId", "fundSource", "acctType", "assetManDept",
                "periodReviewRes", "periodScoreRes", "batchDate", "typeStatus");
        List<List<?>> data = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            data.add(List.of(
                    nullToEmpty(text(row, "secId")),
                    nullToEmpty(text(row, "fundSource")),
                    nullToEmpty(text(row, "acctType")),
                    nullToEmpty(text(row, "assetManDept")),
                    nullToEmpty(text(row, "periodReviewRes")),
                    nullToEmpty(text(row, "periodScoreRes")),
                    nullToEmpty(text(row, "batchDate")),
                    nullToEmpty(text(row, "typeStatus"))));
        }
        String fileName = taskId + ".csv";
        try {
            Path dir = Path.of("target", "fivelevel-exports");
            Files.createDirectories(dir);
            Path file = dir.resolve(fileName);
            try (OutputStream out = Files.newOutputStream(file)) {
                StreamExportWriter.writeCsv(out, headers, data, true);
            }
        } catch (IOException ex) {
            throw new PlatformException(ErrorCode.SYSTEM_ERROR, "五级分类导出失败: " + ex.getMessage(), ex);
        }
        Map<String, Object> receipt = new LinkedHashMap<>();
        receipt.put("taskId", taskId);
        receipt.put("state", "QUEUED");
        receipt.put("fileName", fileName);
        receipt.put("totalRows", data.size());
        receipt.put("operatorId", normalizedOperator(operator));
        return receipt;
    }

    public List<UnifiedDictRepository.DictItem> getDict(String source, String code) {
        return unifiedDictService.getDict(source, code);
    }

    public static Map<String, Object> normalizeColumns(Map<String, Object> input) {
        Map<String, Object> result = new LinkedHashMap<>();
        if (input == null) {
            return result;
        }
        for (Map.Entry<String, Object> entry : input.entrySet()) {
            if (entry.getKey() == null) {
                continue;
            }
            String column = toColumnName(entry.getKey());
            if (column != null) {
                result.put(column, entry.getValue());
            }
        }
        return result;
    }

    public static String toColumnName(String rawKey) {
        String key = rawKey.trim();
        if (key.isEmpty()) {
            return null;
        }
        String lower = key.toLowerCase(Locale.ROOT);
        if ("fundsource".equals(lower) || "fundsorce".equals(lower)) {
            return "FUND_SORCE";
        }
        if (key.contains("_") || key.equals(key.toUpperCase(Locale.ROOT))) {
            return key.toUpperCase(Locale.ROOT);
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < key.length(); i++) {
            char c = key.charAt(i);
            if (Character.isUpperCase(c)) {
                if (i > 0) {
                    sb.append('_');
                }
                sb.append(c);
            } else {
                sb.append(Character.toUpperCase(c));
            }
        }
        String column = sb.toString();
        if ("FUND_SOURCE".equals(column) || "FUND_SORCE".equals(column)) {
            return "FUND_SORCE";
        }
        return column;
    }

    private static void ensureKeyColumn(Map<String, Object> row, String column) {
        Object value = getIgnoreCase(row, column);
        if (value == null) {
            row.put(column, "");
        }
    }

    private static String text(Map<String, Object> map, String camelOrColumn) {
        Object value = getIgnoreCase(map, toColumnName(camelOrColumn));
        if (value == null) {
            return null;
        }
        String text = String.valueOf(value);
        return text.isBlank() ? null : text.trim();
    }

    private static Object getIgnoreCase(Map<String, Object> map, String column) {
        if (map == null || column == null) {
            return null;
        }
        if (map.containsKey(column)) {
            return map.get(column);
        }
        for (Map.Entry<String, Object> entry : map.entrySet()) {
            if (entry.getKey() != null) {
                String normalized = toColumnName(entry.getKey());
                if (entry.getKey().equalsIgnoreCase(column)
                        || (normalized != null && normalized.equalsIgnoreCase(column))) {
                    return entry.getValue();
                }
            }
        }
        return null;
    }

    public static Map<String, Object> toView(Map<String, Object> row) {
        Map<String, Object> view = new LinkedHashMap<>();
        if (row == null) {
            return view;
        }
        for (Map.Entry<String, Object> entry : row.entrySet()) {
            String key = entry.getKey();
            if (key == null || "_SIGN".equalsIgnoreCase(key)) {
                continue;
            }
            String outputKey = "FUND_SORCE".equalsIgnoreCase(key) ? "fundSource" : snakeToCamel(key);
            Object value = entry.getValue();
            if (value instanceof Timestamp ts) {
                value = ts.toLocalDateTime().toString();
            } else if (value instanceof java.sql.Date date) {
                value = date.toLocalDate().toString();
            } else if (value instanceof LocalDateTime || value instanceof LocalDate) {
                value = value.toString();
            }
            view.put(outputKey, value);
        }
        if (row.containsKey("FUND_SORCE") && !view.containsKey("fundSource")) {
            view.put("fundSource", row.get("FUND_SORCE"));
        }
        return view;
    }

    private static String snakeToCamel(String key) {
        String lower = key.toLowerCase(Locale.ROOT);
        StringBuilder sb = new StringBuilder();
        boolean upperNext = false;
        for (int i = 0; i < lower.length(); i++) {
            char c = lower.charAt(i);
            if (c == '_') {
                upperNext = true;
            } else if (upperNext) {
                sb.append(Character.toUpperCase(c));
                upperNext = false;
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private static Timestamp parseTimestamp(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Timestamp ts) {
            return ts;
        }
        if (value instanceof LocalDateTime ldt) {
            return Timestamp.valueOf(ldt);
        }
        if (value instanceof java.util.Date date) {
            return new Timestamp(date.getTime());
        }
        String text = String.valueOf(value).trim();
        if (text.isEmpty()) {
            return null;
        }
        try {
            return Timestamp.valueOf(text);
        } catch (IllegalArgumentException ignored) {
            // try ISO local date-time next
        }
        try {
            return Timestamp.valueOf(LocalDateTime.parse(text));
        } catch (RuntimeException ignored) {
            // try ISO date next
        }
        try {
            return Timestamp.valueOf(LocalDate.parse(text).atStartOfDay());
        } catch (RuntimeException ex) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "非法时间格式: " + value);
        }
    }

    private static LocalDate parseDate(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String text = value.trim();
        if (text.length() == 8 && text.chars().allMatch(Character::isDigit)) {
            return LocalDate.parse(text, DateTimeFormatter.BASIC_ISO_DATE);
        }
        try {
            return LocalDate.parse(text);
        } catch (RuntimeException ignored) {
            try {
                return LocalDateTime.parse(text).toLocalDate();
            } catch (RuntimeException ignoredAgain) {
                if (text.length() >= 10) {
                    return LocalDate.parse(text.substring(0, 10));
                }
                return null;
            }
        }
    }

    private static String firstNonBlank(String first, String fallback) {
        if (first != null && !first.isBlank()) {
            return first.trim();
        }
        if (fallback != null && !fallback.isBlank()) {
            return fallback.trim();
        }
        return null;
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private static String requireText(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, message);
        }
        return value.trim();
    }

    private static String normalizedOperator(String operator) {
        return operator == null || operator.isBlank() ? "system" : operator.trim();
    }
}
