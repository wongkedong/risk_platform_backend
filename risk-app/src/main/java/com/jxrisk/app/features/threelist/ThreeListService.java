package com.jxrisk.app.features.threelist;

import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.app.platform.config.PlatformDataSource;
import com.jxrisk.app.platform.event.DomainEventPublisher;
import com.jxrisk.app.platform.export.StreamExportWriter;
import com.jxrisk.ext.api.DomainEvent;
import com.jxrisk.ext.api.ErrorCode;
import com.jxrisk.ext.api.PageResult;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Three-list (白名单/关注/禁投) service. All business data is stored in ClickHouse
 * ({@code tag_three_*}) through {@link ThreeListRepository}; historical column spellings
 * {@code CUSTER_NAME} and {@code LAST_PERIOD_BANLANCE} are preserved. Exports stream
 * through {@link StreamExportWriter} and register tasks in the {@code export_task}
 * download center.
 */
@Service
@ConditionalOnProperty(name = "features.threelist.enabled", havingValue = "true", matchIfMissing = true)
public class ThreeListService {

    private static final String TENANT_ID = "default";
    private static final String SOURCE = "THREELIST";
    private static final String RISK_TYPE_SUMMARY = "0";
    private static final String RISK_TYPE_DETAIL = "1";
    private static final Set<String> CONTROL_KEYS = Set.of(
            "ITEMS", "PAGE", "PAGESIZE", "PAGENO", "EXPORTNAME", "EXPORT_TYPE", "EXPORTTYPE",
            "FILETYPE", "TYPE", "RESOURCE", "SCOPE", "BIZDATE", "OPERATOR", "FORMAT");

    private final ThreeListRepository repository;
    private final DomainEventPublisher domainEventPublisher;
    private final PlatformDataSource platformDataSource;

    public ThreeListService(ThreeListRepository repository,
                            DomainEventPublisher domainEventPublisher,
                            PlatformDataSource platformDataSource) {
        this.repository = repository;
        this.domainEventPublisher = domainEventPublisher;
        this.platformDataSource = platformDataSource;
    }

    // ------------------------------------------------------------------ summary

    public PageResult<Map<String, Object>> listSummaries(ThreeListRepository.SummaryFilter filter,
                                                         int pageNo, int pageSize) {
        int safePage = Math.max(1, pageNo);
        int safeSize = Math.max(1, Math.min(500, pageSize));
        long total = repository.countSummary(filter);
        List<Map<String, Object>> items = new ArrayList<>();
        for (Map<String, Object> row : repository.findSummaryPage(
                filter, (safePage - 1) * safeSize, safeSize)) {
            items.add(toView(row));
        }
        return PageResult.of(items, total, safePage, safeSize);
    }

    @Transactional
    public Map<String, Object> saveSummary(Map<String, Object> payload, String operator) {
        if (payload == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "三单汇总信息不能为空");
        }
        Map<String, Object> columns = normalizeColumns(payload);
        String customerId = requireText(firstNonBlank(
                text(columns, "customerId"), text(columns, "CUSTOMER_ID")), "客户ID不能为空");
        String batchText = requireText(firstNonBlank(
                text(columns, "batch"), text(columns, "batchDate")), "批次不能为空");
        LocalDate batch = parseDateStrict(batchText);
        Map<String, Object> existing = repository.findSummaryRow(customerId, batch);
        Map<String, Object> row = mergeRow(existing, columns);
        row.put("CUSTOMER_ID", customerId);
        row.put("BATCH", Date.valueOf(batch));
        Object amountChange = getIgnoreCase(row, "AMOUNT_CHANGE");
        row.put("AMOUNT_CHANGE", toDecimal(amountChange, BigDecimal.ZERO, "金额变动"));
        applyAudit(row, existing, operator);
        repository.writeSummary(row, existing != null);
        publishChanged("SAVE_SUMMARY", operator, List.of(ThreeListRepository.TABLE_SUMMARY),
                batch.toString(), Map.of("customerId", customerId));
        return toView(row);
    }

    // ------------------------------------------------------------------ list items

    public PageResult<Map<String, Object>> listItems(ThreeListRepository.ItemFilter filter,
                                                     int pageNo, int pageSize) {
        int safePage = Math.max(1, pageNo);
        int safeSize = Math.max(1, Math.min(500, pageSize));
        long total = repository.countItems(filter);
        List<Map<String, Object>> items = new ArrayList<>();
        for (Map<String, Object> row : repository.findItemPage(
                filter, (safePage - 1) * safeSize, safeSize)) {
            items.add(toView(row));
        }
        return PageResult.of(items, total, safePage, safeSize);
    }

    @Transactional
    public Map<String, Object> saveItem(Map<String, Object> payload, String operator) {
        if (payload == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "三单明细信息不能为空");
        }
        Map<String, Object> columns = normalizeColumns(payload);
        String customerId = requireText(firstNonBlank(
                text(columns, "customerId"), text(columns, "CUSTOMER_ID")), "客户ID不能为空");
        String secId = requireText(firstNonBlank(
                text(columns, "secId"), text(columns, "SEC_ID")), "资产代码不能为空");
        String batchText = requireText(firstNonBlank(
                text(columns, "batch"), text(columns, "batchDate")), "批次不能为空");
        LocalDate batch = parseDateStrict(batchText);
        Map<String, Object> existing = repository.findItemRow(customerId, secId, batch);
        Map<String, Object> row = mergeRow(existing, columns);
        row.put("CUSTOMER_ID", customerId);
        row.put("SEC_ID", secId);
        row.put("BATCH", Date.valueOf(batch));
        Object lastPeriodBanlance = getIgnoreCase(row, "LAST_PERIOD_BANLANCE");
        row.put("LAST_PERIOD_BANLANCE",
                toDecimal(lastPeriodBanlance, null, "上期末业务余额"));
        applyAudit(row, existing, operator);
        repository.writeItem(row, existing != null);
        publishChanged("SAVE_ITEM", operator, List.of(ThreeListRepository.TABLE_LIST),
                batch.toString(), Map.of("customerId", customerId, "secId", secId));
        return toView(row);
    }

    // ------------------------------------------------------------------ batches

    public List<Map<String, Object>> listBatches(String isValid, String batch) {
        LocalDate batchDate = parseDateLenient(batch);
        ThreeListRepository.BatchFilter filter = new ThreeListRepository.BatchFilter(batchDate, isValid);
        List<Map<String, Object>> items = new ArrayList<>();
        for (Map<String, Object> row : repository.findBatchPage(filter, 0, 1000)) {
            items.add(toView(row));
        }
        return List.copyOf(items);
    }

    @Transactional
    public Map<String, Object> createBatch(Map<String, Object> payload, String operator) {
        if (payload == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "批次信息不能为空");
        }
        Map<String, Object> columns = normalizeColumns(payload);
        String batchText = requireText(firstNonBlank(
                text(columns, "batch"), text(columns, "batchDate")), "批次不能为空");
        LocalDate batch = parseDateStrict(batchText);
        String isValid = firstNonBlank(text(columns, "isValid"), "1");
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("BATCH", Date.valueOf(batch));
        row.put("IS_VALID", isValid);
        if ("1".equals(isValid)) {
            repository.upsertBatch(row);
        } else {
            repository.insertBatch(row);
        }
        publishChanged("CREATE_BATCH", operator, List.of(ThreeListRepository.TABLE_BATCH),
                batch.toString(), Map.of("batch", batch.toString(), "isValid", isValid));
        return toView(row);
    }

    @Transactional
    public Map<String, Object> activateBatch(String batchId, String operator) {
        String batchText = requireText(batchId, "批次不能为空");
        LocalDate batch = parseDateStrict(batchText);
        Map<String, Object> previous = repository.findActiveBatch();
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("BATCH", Date.valueOf(batch));
        row.put("IS_VALID", "1");
        repository.upsertBatch(row);
        publishChanged("ACTIVATE_BATCH", operator, List.of(ThreeListRepository.TABLE_BATCH),
                batch.toString(), Map.of("batch", batch.toString()));
        Map<String, Object> view = toView(row);
        if (previous != null) {
            Object previousBatch = previous.get("BATCH");
            view.put("previousBatch", previousBatch == null ? null : previousBatch.toString());
        }
        return view;
    }

    // ------------------------------------------------------------------ department leads

    public List<Map<String, Object>> listDepartmentLeads(String deptId, String keyword) {
        ThreeListRepository.DepartmentLeadFilter filter =
                new ThreeListRepository.DepartmentLeadFilter(deptId, keyword);
        List<Map<String, Object>> items = new ArrayList<>();
        for (Map<String, Object> row : repository.findDepartmentLeadPage(filter, 0, 1000)) {
            items.add(toView(row));
        }
        return List.copyOf(items);
    }

    @Transactional
    public Map<String, Object> saveDepartmentLead(Map<String, Object> payload, String operator) {
        if (payload == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "部门责任人信息不能为空");
        }
        Map<String, Object> columns = normalizeColumns(payload);
        Object managePerson = columns.remove("MANAGE_PERSON");
        if (managePerson != null && !columns.containsKey("MANAGEMENT_PERSON")) {
            columns.put("MANAGEMENT_PERSON", managePerson);
        }
        String deptId = requireText(firstNonBlank(
                text(columns, "deptId"), text(columns, "DEPT_ID")), "部门代码不能为空");
        Map<String, Object> existing = repository.findDepartmentLead(deptId);
        Map<String, Object> row = mergeRow(existing, columns);
        row.put("DEPT_ID", deptId);
        if (!(row.get("CREATE_TIME") instanceof Timestamp)) {
            Timestamp parsed = parseTimestamp(row.get("CREATE_TIME"));
            row.put("CREATE_TIME", parsed == null ? Timestamp.valueOf(LocalDateTime.now()) : parsed);
        }
        repository.writeDepartmentLead(row, existing != null);
        publishChanged("SAVE_DEPARTMENT_LEAD", operator,
                List.of(ThreeListRepository.TABLE_DEPARTMENT_LEAD),
                LocalDate.now().toString(), Map.of("deptId", deptId));
        return toView(row);
    }

    // ------------------------------------------------------------------ risk logs

    public List<Map<String, Object>> listRiskLogs(ThreeListRepository.RiskLogFilter filter) {
        List<Map<String, Object>> items = new ArrayList<>();
        for (Map<String, Object> row : repository.findRiskLogPage(filter, 0, 1000)) {
            items.add(toView(row));
        }
        return List.copyOf(items);
    }

    @Transactional
    public Map<String, Object> saveRiskLog(Map<String, Object> payload, String operator) {
        if (payload == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "三单风险日志不能为空");
        }
        Map<String, Object> columns = normalizeColumns(payload);
        String riskType = normalizeRiskType(firstNonBlank(
                text(columns, "riskType"), text(columns, "RISK_TYPE")));
        if (riskType == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "风险类型不能为空");
        }
        String secId = firstNonBlank(text(columns, "secId"), text(columns, "SEC_ID"));
        String customerId = firstNonBlank(text(columns, "customerId"), text(columns, "CUSTOMER_ID"));
        if (RISK_TYPE_SUMMARY.equals(riskType)) {
            if (secId == null) {
                secId = "0";
            }
            if (customerId == null) {
                customerId = "0";
            }
        } else {
            if (customerId == null) {
                customerId = "0";
            }
            if (secId == null) {
                secId = "0";
            }
        }
        Timestamp now = Timestamp.valueOf(LocalDateTime.now());
        Map<String, Object> row = mergeRow(null, columns);
        row.put("SEC_ID", secId);
        row.put("CUSTOMER_ID", customerId);
        row.put("RISK_TYPE", riskType);
        row.put("OPINION_TIME", nonNullTimestamp(row.get("OPINION_TIME"), now));
        row.put("COMMENT_TIME", nonNullTimestamp(row.get("COMMENT_TIME"), now));
        row.put("CREATE_TIME", nonNullTimestamp(row.get("CREATE_TIME"), now));
        row.put("UPDATE_TIME", nonNullTimestamp(row.get("UPDATE_TIME"), now));
        repository.insertRiskLog(row);
        publishChanged("SAVE_RISK_LOG", operator, List.of(ThreeListRepository.TABLE_RISK_LOG),
                LocalDate.now().toString(), Map.of("riskType", riskType,
                        "secId", secId, "customerId", customerId));
        return toView(row);
    }

    // ------------------------------------------------------------------ exports

    public Map<String, Object> submitExport(Map<String, Object> payload, String operator) {
        Map<String, Object> body = payload == null ? Map.of() : payload;
        String scope = firstNonBlank(text(body, "type"), text(body, "exportType"),
                text(body, "resource"), text(body, "scope"));
        boolean exportItems = scope != null && (scope.toLowerCase(Locale.ROOT).contains("item")
                || scope.toLowerCase(Locale.ROOT).contains("detail")
                || scope.toLowerCase(Locale.ROOT).contains("list"));
        String fileType = firstNonBlank(text(body, "fileType"), "CSV").toUpperCase(Locale.ROOT);
        boolean xlsx = "XLSX".equals(fileType) || "XLS".equals(fileType);
        String effectiveFileType = xlsx ? "XLSX" : "CSV";
        String extension = xlsx ? "xlsx" : "csv";
        String exportName = firstNonBlank(text(body, "exportName"),
                exportItems ? "三单明细导出" : "三单汇总导出");
        String taskId = "thl-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);

        List<String> headers;
        List<List<?>> data = new ArrayList<>();
        if (exportItems) {
            ThreeListRepository.ItemFilter filter = new ThreeListRepository.ItemFilter(
                    text(body, "customerId"), text(body, "secId"),
                    parseDateLenient(firstNonBlank(text(body, "batch"), text(body, "batchDate"))),
                    text(body, "marketId"), text(body, "riskClass"), text(body, "custerName"),
                    text(body, "keyword"), text(body, "isSubmit"));
            headers = List.of("customerId", "secId", "batch", "custerName", "lastPeriodBanlance",
                    "riskClass", "department", "isSubmit");
            for (Map<String, Object> row : repository.findItemPage(filter, 0, 5000)) {
                data.add(List.of(
                        nullToEmpty(cell(row, "CUSTOMER_ID")),
                        nullToEmpty(cell(row, "SEC_ID")),
                        nullToEmpty(cell(row, "BATCH")),
                        nullToEmpty(cell(row, "CUSTER_NAME")),
                        nullToEmpty(cell(row, "LAST_PERIOD_BANLANCE")),
                        nullToEmpty(cell(row, "RISK_CLASS")),
                        nullToEmpty(cell(row, "DEPARTMENT")),
                        nullToEmpty(cell(row, "IS_SUBMIT"))));
            }
        } else {
            ThreeListRepository.SummaryFilter filter = new ThreeListRepository.SummaryFilter(
                    text(body, "customerId"),
                    parseDateLenient(firstNonBlank(text(body, "batch"), text(body, "batchDate"))),
                    text(body, "riskLevel"), text(body, "custerName"),
                    text(body, "keyword"), text(body, "isSubmit"));
            headers = List.of("customerId", "batch", "riskLevel", "custerName",
                    "groupCompany", "amountChange", "isSubmit");
            for (Map<String, Object> row : repository.findSummaryPage(filter, 0, 5000)) {
                data.add(List.of(
                        nullToEmpty(cell(row, "CUSTOMER_ID")),
                        nullToEmpty(cell(row, "BATCH")),
                        nullToEmpty(cell(row, "RISK_LEVEL")),
                        nullToEmpty(cell(row, "CUSTER_NAME")),
                        nullToEmpty(cell(row, "GROUP_COMPANY")),
                        nullToEmpty(cell(row, "AMOUNT_CHANGE")),
                        nullToEmpty(cell(row, "IS_SUBMIT"))));
            }
        }

        String storedFileName = exportName + "." + extension;
        Path file;
        try {
            Path dir = Path.of("target", "threelist-exports");
            Files.createDirectories(dir);
            file = dir.resolve(taskId + "." + extension);
            try (OutputStream out = Files.newOutputStream(file)) {
                if (xlsx) {
                    StreamExportWriter.writeXlsx(out, exportItems ? "三单明细" : "三单汇总", headers, data);
                } else {
                    StreamExportWriter.writeCsv(out, headers, data, true);
                }
            }
        } catch (IOException ex) {
            throw new PlatformException(ErrorCode.SYSTEM_ERROR, "三单导出失败: " + ex.getMessage(), ex);
        }
        String resultFile = file.toAbsolutePath().toString();
        registerExportTask(taskId, operator, exportName, effectiveFileType, storedFileName,
                resultFile, data.size(), body);
        Map<String, Object> receipt = new LinkedHashMap<>();
        receipt.put("taskId", taskId);
        receipt.put("state", "QUEUED");
        receipt.put("fileName", storedFileName);
        receipt.put("fileType", effectiveFileType);
        receipt.put("totalRows", data.size());
        receipt.put("resultFile", resultFile);
        receipt.put("operatorId", normalizedOperator(operator));
        return receipt;
    }

    private void registerExportTask(String taskId, String operator, String exportName,
                                    String fileType, String fileName, String resultFile,
                                    long totalRows, Map<String, Object> params) {
        JdbcTemplate jdbc = platformDataSource.jdbcTemplate();
        Timestamp now = Timestamp.valueOf(LocalDateTime.now());
        String user = normalizedOperator(operator);
        try {
            jdbc.update("INSERT INTO export_task "
                            + "(TASK_ID, FUNCTION_NAME, FUNCTION_CODE, USER_ID, USER_NAME, FILE_TYPE, "
                            + "BUSINESS_PARAMS, VIEW_PARAMS, PARAM_MD5, STATUS, RETRY_COUNT, "
                            + "REUSLT_FILE, FILE_NAME, TOTAL_ROWS, CREATED_TIME, UPDATE_TIME, "
                            + "LOCK_VERSION, DEL_FLAG) "
                            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    taskId, exportName, "THREELIST_EXPORT", user, user, fileType,
                    safeParams(params), safeParams(params), "0", "QUEUED", 0,
                    resultFile, fileName, totalRows, now, now, 0, 0);
        } catch (RuntimeException ignored) {
            // export_task table is optional outside the full download-center schema.
        }
        try {
            jdbc.update("INSERT INTO user_download_task "
                            + "(REQUEST_ID, USER_ID, FILE_NAME, FILE_DATA_SIZE, TOTAL_DATA_SIZE, "
                            + "CURRENT_PROGRESS, STATUS, CREATE_USER, CREATE_TIME, UPDATE_USER, UPDATE_TIME) "
                            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    taskId, user, fileName, 0, totalRows, BigDecimal.ZERO, "queued",
                    user, now, user, now);
        } catch (RuntimeException ignored) {
            // user_download_task is optional outside the full download-center schema.
        }
    }

    // ------------------------------------------------------------------ events

    private void publishChanged(String operation, String operator, List<String> tables,
                                String bizDate, Map<String, Object> extra) {
        String date = firstNonBlank(bizDate, LocalDate.now().toString());
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("operation", operation);
        payload.put("operatorId", normalizedOperator(operator));
        payload.put("affectedResources", tables);
        payload.put("affectedBizDates", List.of(date));
        if (extra != null) {
            payload.putAll(extra);
        }
        domainEventPublisher.publishAfterCommit(new DomainEvent(
                UUID.randomUUID().toString().replace("-", ""),
                DomainEvent.EVENT_THREELIST_CHANGED,
                SOURCE,
                DomainEvent.STATE_SUCCEEDED,
                TENANT_ID,
                date,
                tables,
                tables,
                tables,
                Instant.now(),
                payload));
    }

    // ------------------------------------------------------------------ helpers

    private static Map<String, Object> mergeRow(Map<String, Object> existing,
                                                Map<String, Object> incoming) {
        Map<String, Object> row = new LinkedHashMap<>();
        if (existing != null) {
            for (Map.Entry<String, Object> entry : existing.entrySet()) {
                if (entry.getKey() != null && !"_SIGN".equalsIgnoreCase(entry.getKey())) {
                    row.put(entry.getKey().toUpperCase(Locale.ROOT), entry.getValue());
                }
            }
        }
        if (incoming != null) {
            for (Map.Entry<String, Object> entry : incoming.entrySet()) {
                if (entry.getKey() == null || "_SIGN".equalsIgnoreCase(entry.getKey())
                        || CONTROL_KEYS.contains(entry.getKey())) {
                    continue;
                }
                row.put(entry.getKey(), entry.getValue());
            }
        }
        return row;
    }

    private static void applyAudit(Map<String, Object> row, Map<String, Object> existing,
                                   String operator) {
        Timestamp now = Timestamp.valueOf(LocalDateTime.now());
        String user = normalizedOperator(operator);
        Object createUser = row.get("CREATE_USER");
        if (existing == null || createUser == null || String.valueOf(createUser).isBlank()) {
            if (!(createUser instanceof String text && !text.isBlank())) {
                row.put("CREATE_USER", user);
            }
        }
        if (!(row.get("CREATE_TIME") instanceof Timestamp)) {
            Timestamp parsed = parseTimestamp(row.get("CREATE_TIME"));
            row.put("CREATE_TIME", parsed == null ? now : parsed);
        }
        row.put("UPDATE_USER", user);
        row.put("UPDATE_TIME", now);
        Object updateMethod = row.get("UPDATE_METHOD");
        if (updateMethod == null || String.valueOf(updateMethod).isBlank()) {
            row.put("UPDATE_METHOD", "MANUAL");
        }
        Object isSubmit = row.get("IS_SUBMIT");
        if (isSubmit == null || String.valueOf(isSubmit).isBlank()) {
            row.put("IS_SUBMIT", "0");
        }
    }

    private static String normalizeRiskType(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String value = raw.trim();
        if ("0".equals(value) || RISK_TYPE_SUMMARY.equals(value)
                || "SUMMARY".equalsIgnoreCase(value) || "汇总".equals(value)) {
            return RISK_TYPE_SUMMARY;
        }
        if ("1".equals(value) || RISK_TYPE_DETAIL.equals(value)
                || "DETAIL".equalsIgnoreCase(value) || "明细".equals(value)) {
            return RISK_TYPE_DETAIL;
        }
        throw new PlatformException(ErrorCode.INVALID_PARAMETER, "风险类型仅支持 0(汇总)/1(明细): " + raw);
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
        if ("custername".equals(lower) || "customername".equals(lower)) {
            return "CUSTER_NAME";
        }
        if ("lastperiodbanlance".equals(lower) || "lastperiodbalance".equals(lower)) {
            return "LAST_PERIOD_BANLANCE";
        }
        if ("batch".equals(lower) || "batchdate".equals(lower)) {
            return "BATCH";
        }
        if ("isvalid".equals(lower) || "valid".equals(lower)) {
            return "IS_VALID";
        }
        if ("risktype".equals(lower)) {
            return "RISK_TYPE";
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
        return sb.toString();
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

    private static String cell(Map<String, Object> row, String column) {
        if (row == null) {
            return null;
        }
        Object value = row.get(column);
        if (value == null) {
            value = getIgnoreCase(row, column);
        }
        if (value == null) {
            return null;
        }
        if (value instanceof BigDecimal decimal) {
            return decimal.toPlainString();
        }
        if (value instanceof Timestamp ts) {
            return ts.toLocalDateTime().toString();
        }
        return String.valueOf(value);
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
            String upper = key.toUpperCase(Locale.ROOT);
            Object value = entry.getValue();
            if (value instanceof Timestamp ts) {
                value = ts.toLocalDateTime().toString();
            } else if (value instanceof java.sql.Date date) {
                value = date.toLocalDate().toString();
            } else if (value instanceof LocalDateTime || value instanceof LocalDate) {
                value = value.toString();
            }
            String camelKey = snakeToCamel(upper);
            view.put(camelKey, value);
            view.put(upper, value);
            if ("BATCH".equals(upper)) {
                view.put("batchDate", value);
            }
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

    private static BigDecimal toDecimal(Object value, BigDecimal fallback, String field) {
        if (value == null) {
            return fallback;
        }
        if (value instanceof BigDecimal decimal) {
            return decimal;
        }
        if (value instanceof Number number) {
            return new BigDecimal(String.valueOf(number));
        }
        String text = String.valueOf(value).trim();
        if (text.isEmpty()) {
            return fallback;
        }
        try {
            return new BigDecimal(text);
        } catch (NumberFormatException ex) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, field + "必须为数字: " + value);
        }
    }

    private static Timestamp nonNullTimestamp(Object value, Timestamp fallback) {
        if (value instanceof Timestamp ts) {
            return ts;
        }
        Timestamp parsed = parseTimestamp(value);
        return parsed == null ? fallback : parsed;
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
        if (value instanceof LocalDate localDate) {
            return Timestamp.valueOf(localDate.atStartOfDay());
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

    private static LocalDate parseDateStrict(String value) {
        LocalDate parsed = parseDateLenient(value);
        if (parsed == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "非法日期格式: " + value);
        }
        return parsed;
    }

    static LocalDate parseDateLenient(String value) {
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
            // try date-time formats
        }
        try {
            return LocalDateTime.parse(text).toLocalDate();
        } catch (RuntimeException ignored) {
            if (text.length() >= 10) {
                try {
                    return LocalDate.parse(text.substring(0, 10));
                } catch (RuntimeException ignoredAgain) {
                    return null;
                }
            }
            return null;
        }
    }

    private static String safeParams(Map<String, Object> params) {
        if (params == null || params.isEmpty()) {
            return "{}";
        }
        StringBuilder sb = new StringBuilder("{");
        boolean first = true;
        for (Map.Entry<String, Object> entry : params.entrySet()) {
            if (entry.getKey() == null) {
                continue;
            }
            if (!first) {
                sb.append(',');
            }
            first = false;
            sb.append('"').append(entry.getKey().replace("\"", "\\\"")).append("\":\"")
                    .append(String.valueOf(entry.getValue()).replace("\"", "\\\"")).append('"');
        }
        return sb.append('}').toString();
    }

    private static String firstNonBlank(String... values) {
        if (values == null) {
            return null;
        }
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value.trim();
            }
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
