package com.jxrisk.app.features.integration.export;

import com.jxdatamid.spi.model.AsyncReceipt;
import com.jxrisk.app.acl.fin.FinAsyncStressAdapter;
import com.jxrisk.app.acl.fin.FinPyResultRequest;
import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.app.platform.auth.CurrentUserContext;
import com.jxrisk.app.platform.config.PlatformDataSource;
import com.jxrisk.app.platform.export.StreamExportWriter;
import com.jxrisk.ext.api.ErrorCode;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Unified asynchronous export service for {@code pyExport} and {@code itbDownload}.
 *
 * <p>Submits to the Phase 1 ACL {@code fin-heavy} queue through
 * {@link FinAsyncStressAdapter} (which builds the invocation via the fin adapter),
 * registers the task in {@code export_task} with the legacy column {@code REUSLT_FILE}
 * and mirrors progress into {@code user_download_task}. Request fields are mapped
 * explicitly (fixing the legacy {@code BeanUtil.copyProperties(empty, target)} overwrite
 * bug) and the current user is always resolved server-side from
 * {@link CurrentUserContext} (fixing the legacy empty {@code CurUserDto}). Export files
 * are materialized via {@link StreamExportWriter} so CSV formula injection is prevented.</p>
 */
@Service
@ConditionalOnProperty(name = "features.integration.enabled", havingValue = "true", matchIfMissing = true)
public class UnifiedExportService {

    public static final String ITB_GROUP_RESOURCE = "ITB_DOWNLOAD_GROUP_API";
    public static final String ITB_RANK_RESOURCE = "ITB_DOWNLOAD_RANK_API";
    public static final String ITB_NAV_RESOURCE = "ITB_DOWNLOAD_PTL_NET_API";

    private final FinAsyncStressAdapter asyncAdapter;
    private final JdbcTemplate jdbc;

    public UnifiedExportService(FinAsyncStressAdapter asyncAdapter,
                                PlatformDataSource platformDataSource) {
        this.asyncAdapter = asyncAdapter;
        this.jdbc = platformDataSource.jdbcTemplate();
    }

    @Transactional
    public AsyncReceipt submitPyExport(Map<String, Object> payload, String operator) {
        Map<String, Object> body = payload == null ? Map.of() : payload;
        String effectiveOperator = effectiveOperator(operator);
        String resource = firstText(body, "resource", "apiName", "viewName");
        if (resource == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "resource 不能为空");
        }
        Map<String, Object> paramMaps = asMap(body, "paramMaps", "param_maps", "params");
        Map<String, Object> param = asMap(body, "param");
        String apiCallType = firstText(body, "apiCallType", "api_call_type");
        Integer startrow = intValue(body, "startrow", "startRow");
        Integer rownum = intValue(body, "rownum", "rowNum");
        String fileType = normalizeFileType(firstText(body, "fileType", "file_type"));
        String exportName = firstText(body, "exportName", "export_name");
        String effectiveExportName = exportName == null ? resource : exportName;
        Map<String, Object> rawFlags = new LinkedHashMap<>(body);
        rawFlags.put("columns", body.get("columns"));
        FinPyResultRequest finRequest = new FinPyResultRequest(
                resource, paramMaps, param, apiCallType, startrow, rownum,
                rawFlags, fileType, effectiveExportName);
        AsyncReceipt receipt = asyncAdapter.submitExport(finRequest, effectiveOperator);
        registerExportTask(receipt.taskId(), effectiveOperator, resource, resource,
                fileType, effectiveExportName, body);
        return receipt;
    }

    @Transactional
    public AsyncReceipt submitItbExport(Map<String, Object> payload, String operator) {
        Map<String, Object> body = payload == null ? Map.of() : payload;
        String effectiveOperator = effectiveOperator(operator);
        String resource = resolveItbResource(body);
        Map<String, Object> paramMaps = new LinkedHashMap<>(
                asMap(body, "paramMaps", "param_maps", "params"));
        if (paramMaps.isEmpty()) {
            // Preserve flat business params while excluding endpoint control fields.
            body.forEach((key, value) -> {
                if (key != null && !isControlField(key)) {
                    paramMaps.put(key, value);
                }
            });
        }
        paramMaps.put("SYS_ID", "cebweb");
        applyServerSideCurrentUser(paramMaps, effectiveOperator);
        String fileType = normalizeFileType(firstText(body, "fileType", "file_type"));
        String exportName = firstText(body, "exportName", "export_name");
        String effectiveExportName = exportName == null ? defaultItbExportName(resource) : exportName;
        FinPyResultRequest finRequest = new FinPyResultRequest(
                resource, paramMaps, Map.of(), firstText(body, "apiCallType", "api_call_type"),
                null, null, new LinkedHashMap<>(body), fileType, effectiveExportName);
        AsyncReceipt receipt = asyncAdapter.submitExport(finRequest, effectiveOperator);
        registerExportTask(receipt.taskId(), effectiveOperator, effectiveExportName, resource,
                fileType, effectiveExportName, body);
        return receipt;
    }

    /**
     * Materializes an export result file using the shared {@link StreamExportWriter}
     * (CSV cells are automatically protected against formula injection).
     */
    public void writeExportFile(Path target,
                                String fileType,
                                List<String> headers,
                                Iterable<? extends List<?>> rows) {
        if (target == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "导出文件路径不能为空");
        }
        try {
            Path parent = target.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            try (OutputStream out = new FileOutputStream(target.toFile())) {
                if ("CSV".equalsIgnoreCase(fileType)) {
                    StreamExportWriter.writeCsv(out, headers, rows, true);
                } else {
                    StreamExportWriter.writeXlsx(out, "导出结果", headers, rows);
                }
            }
        } catch (IOException ex) {
            throw new PlatformException(ErrorCode.SYSTEM_ERROR, "写入导出文件失败: " + ex.getMessage(), ex);
        }
    }

    public ExportTaskInfo getExportTask(String taskId) {
        if (taskId == null || taskId.isBlank()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "任务编号不能为空");
        }
        List<ExportTaskInfo> rows = jdbc.query(
                "SELECT TASK_ID, USER_ID, FILE_NAME, REUSLT_FILE, FILE_TYPE, STATUS "
                        + "FROM export_task WHERE TASK_ID = ?",
                (rs, rowNum) -> new ExportTaskInfo(
                        rs.getString("TASK_ID"),
                        rs.getString("USER_ID"),
                        rs.getString("FILE_NAME"),
                        rs.getString("REUSLT_FILE"),
                        rs.getString("FILE_TYPE"),
                        rs.getString("STATUS")),
                taskId);
        if (rows.isEmpty()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "导出任务不存在: " + taskId);
        }
        return rows.get(0);
    }

    public ExportDownload downloadExportFile(String taskId, String operator) {
        ExportTaskInfo task = getExportTask(taskId);
        if (!task.owner().equals(operator)) {
            throw new PlatformException(ErrorCode.FORBIDDEN, "无权下载其他用户的导出文件");
        }
        if (task.resultFile() == null || task.resultFile().isBlank()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "导出文件尚未生成");
        }
        Path path = Path.of(task.resultFile());
        if (!Files.isRegularFile(path)) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "导出文件尚未生成");
        }
        try {
            byte[] content = Files.readAllBytes(path);
            String fileType = task.fileType() == null ? "XLSX" : task.fileType().toUpperCase(Locale.ROOT);
            String contentType = "CSV".equals(fileType)
                    ? "text/csv; charset=UTF-8"
                    : "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
            String fileName = task.fileName() == null || task.fileName().isBlank()
                    ? taskId + "." + fileType.toLowerCase(Locale.ROOT) : task.fileName();
            return new ExportDownload(content, fileName, contentType, task.resultFile());
        } catch (IOException ex) {
            throw new PlatformException(ErrorCode.SYSTEM_ERROR, "读取导出文件失败: " + ex.getMessage(), ex);
        }
    }

    private void registerExportTask(String taskId,
                                    String operator,
                                    String functionName,
                                    String functionCode,
                                    String fileType,
                                    String exportName,
                                    Map<String, Object> params) {
        String extension = "CSV".equals(fileType) ? "csv" : "xlsx";
        String resultFile = "exports/" + taskId + "." + extension;
        String fileName = (exportName == null || exportName.isBlank() ? functionName : exportName)
                + "." + extension;
        LocalDateTime now = LocalDateTime.now();
        int updated = jdbc.update(
                "UPDATE export_task SET REUSLT_FILE = ?, FILE_NAME = ?, FILE_TYPE = ?, "
                        + "FUNCTION_NAME = ?, FUNCTION_CODE = ?, UPDATE_TIME = ? WHERE TASK_ID = ?",
                resultFile, fileName, fileType, functionName, functionCode,
                Timestamp.valueOf(now), taskId);
        if (updated == 0) {
            jdbc.update("INSERT INTO export_task "
                            + "(TASK_ID, FUNCTION_NAME, FUNCTION_CODE, USER_ID, USER_NAME, FILE_TYPE, "
                            + "BUSINESS_PARAMS, VIEW_PARAMS, PARAM_MD5, STATUS, RETRY_COUNT, "
                            + "REUSLT_FILE, FILE_NAME, CREATED_TIME, UPDATE_TIME, LOCK_VERSION, DEL_FLAG) "
                            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    taskId, functionName, functionCode, operator, operator, fileType,
                    safeJson(params), safeJson(params), "0", "QUEUED", 0,
                    resultFile, fileName, Timestamp.valueOf(now), Timestamp.valueOf(now), 0, 0);
        }
        Integer existingDownloads = jdbc.queryForObject(
                "SELECT COUNT(*) FROM user_download_task WHERE REQUEST_ID = ?", Integer.class, taskId);
        if (existingDownloads != null && existingDownloads > 0) {
            jdbc.update("UPDATE user_download_task SET FILE_NAME = ?, STATUS = ?, "
                            + "UPDATE_USER = ?, UPDATE_TIME = ? WHERE REQUEST_ID = ?",
                    fileName, "queued", operator, Timestamp.valueOf(now), taskId);
        } else {
            jdbc.update("INSERT INTO user_download_task "
                            + "(REQUEST_ID, USER_ID, FILE_NAME, FILE_DATA_SIZE, TOTAL_DATA_SIZE, "
                            + "CURRENT_PROGRESS, STATUS, CREATE_USER, CREATE_DEPT, CREATE_TIME, "
                            + "UPDATE_USER, UPDATE_TIME) "
                            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    taskId, operator, fileName, 0, 0L, java.math.BigDecimal.ZERO,
                    "queued", operator, null, Timestamp.valueOf(now), operator, Timestamp.valueOf(now));
        }
    }

    private String resolveItbResource(Map<String, Object> body) {
        String explicit = firstText(body, "resource", "apiName");
        if (explicit != null) {
            if (explicit.startsWith("ITB_DOWNLOAD_")) {
                return explicit;
            }
            String mapped = mapItbKind(explicit);
            if (mapped != null) {
                return mapped;
            }
            return explicit;
        }
        String kind = firstText(body, "exportType", "type", "kind");
        String mapped = mapItbKind(kind == null ? "GROUP" : kind);
        if (mapped == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "不支持的 itb 导出类型: " + kind);
        }
        return mapped;
    }

    private static String mapItbKind(String kind) {
        if (kind == null) {
            return null;
        }
        return switch (kind.trim().toUpperCase(Locale.ROOT)) {
            case "GROUP", "ITB_GROUP", "GROUP_DOWNLOAD" -> ITB_GROUP_RESOURCE;
            case "RANK", "RANKING", "ITB_RANK" -> ITB_RANK_RESOURCE;
            case "NAV", "PTL", "PTL_NET", "NET_VALUE" -> ITB_NAV_RESOURCE;
            default -> null;
        };
    }

    private static String defaultItbExportName(String resource) {
        if (ITB_RANK_RESOURCE.equals(resource)) {
            return "同业排名导出";
        }
        if (ITB_NAV_RESOURCE.equals(resource)) {
            return "产品净值导出";
        }
        return "同业分组导出";
    }

    private static void applyServerSideCurrentUser(Map<String, Object> paramMaps, String fallbackUserId) {
        CurrentUserContext.CurrentUser current = CurrentUserContext.current().orElse(null);
        String userId = current == null ? fallbackUserId : current.userId();
        Map<String, Object> curUser = new LinkedHashMap<>();
        curUser.put("userId", userId);
        paramMaps.put("CUR_USER_ID", userId);
        if (current != null) {
            curUser.put("orgId", current.orgId());
            curUser.put("adminFlag", current.adminFlag());
            curUser.put("permissions", current.permissions());
            if (current.orgId() != null) {
                paramMaps.put("CUR_ORG_ID", current.orgId());
            }
        }
        paramMaps.put("curUser", curUser);
    }

    private static boolean isControlField(String key) {
        String normalized = key.toLowerCase(Locale.ROOT);
        return normalized.equals("exporttype") || normalized.equals("type") || normalized.equals("kind")
                || normalized.equals("filetype") || normalized.equals("file_type")
                || normalized.equals("exportname") || normalized.equals("export_name")
                || normalized.equals("resource") || normalized.equals("parammaps")
                || normalized.equals("param_maps") || normalized.equals("params");
    }

    private static String effectiveOperator(String operator) {
        return operator == null || operator.isBlank() ? "system" : operator.trim();
    }

    private static String normalizeFileType(String fileType) {
        if (fileType == null || fileType.isBlank()) {
            return "XLSX";
        }
        String upper = fileType.trim().toUpperCase(Locale.ROOT);
        return "CSV".equals(upper) ? "CSV" : "XLSX";
    }

    private static String safeJson(Object value) {
        if (value == null) {
            return "{}";
        }
        String text = String.valueOf(value);
        return text.length() > 2000 ? text.substring(0, 2000) : text;
    }

    private static Map<String, Object> asMap(Map<String, Object> payload, String... keys) {
        for (String key : keys) {
            Object value = payload.get(key);
            if (value instanceof Map<?, ?> map) {
                Map<String, Object> result = new LinkedHashMap<>();
                map.forEach((k, v) -> {
                    if (k != null && v != null) {
                        result.put(String.valueOf(k), v);
                    }
                });
                return result;
            }
        }
        return Map.of();
    }

    private static String firstText(Map<String, Object> payload, String... keys) {
        for (String key : keys) {
            Object value = payload.get(key);
            if (value != null) {
                String text = String.valueOf(value);
                if (!text.isBlank() && !"null".equalsIgnoreCase(text)) {
                    return text.trim();
                }
            }
        }
        return null;
    }

    private static Integer intValue(Map<String, Object> payload, String... keys) {
        for (String key : keys) {
            Object value = payload.get(key);
            if (value instanceof Number number) {
                return number.intValue();
            }
            if (value != null) {
                try {
                    return Integer.parseInt(String.valueOf(value).trim());
                } catch (NumberFormatException ignored) {
                    return null;
                }
            }
        }
        return null;
    }

    public record ExportTaskInfo(String taskId,
                                 String owner,
                                 String fileName,
                                 String resultFile,
                                 String fileType,
                                 String status) {
    }

    public record ExportDownload(byte[] content,
                                 String fileName,
                                 String contentType,
                                 String resultFile) {
    }
}
