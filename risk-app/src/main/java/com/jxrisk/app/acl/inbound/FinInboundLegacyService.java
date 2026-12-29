package com.jxrisk.app.acl.inbound;

import com.jxrisk.app.acl.fin.FinAsyncStressAdapter;
import com.jxrisk.app.acl.log.InterfaceLogWriter;
import com.jxrisk.app.acl.log.SensitiveLogSanitizer;
import com.jxrisk.app.datamid.model.MetadataRepository;
import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.ext.api.ErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Inbound legacy facade service keeping the 155 legacy fin notebooks working:
 * model config / db connection / user port queries plus dual-path export completion callbacks.
 */
@Service
public class FinInboundLegacyService {

    private static final Logger log = LoggerFactory.getLogger(FinInboundLegacyService.class);

    private final MetadataRepository metadataRepository;
    private final FinAsyncStressAdapter asyncAdapter;
    private final InterfaceLogWriter interfaceLogWriter;
    private final SensitiveLogSanitizer sanitizer;
    private final DataSource dataSource;

    public FinInboundLegacyService(MetadataRepository metadataRepository,
                                   FinAsyncStressAdapter asyncAdapter,
                                   InterfaceLogWriter interfaceLogWriter,
                                   SensitiveLogSanitizer sanitizer,
                                   @Qualifier("aclDataSource") DataSource dataSource) {
        this.metadataRepository = metadataRepository;
        this.asyncAdapter = asyncAdapter;
        this.interfaceLogWriter = interfaceLogWriter;
        this.sanitizer = sanitizer;
        this.dataSource = dataSource;
    }

    public Map<String, Object> getModelConfigList(Map<String, Object> request) {
        List<String> requestedCodes = extractStringList(request, "mode_codes", "modeCodes", "modelCodes");
        String singleCode = firstText(request, "dataModelCode", "modelCode");
        if ((requestedCodes == null || requestedCodes.isEmpty()) && singleCode != null && !singleCode.isBlank()) {
            requestedCodes = List.of(singleCode.trim());
        }
        List<String> codes = requestedCodes == null || requestedCodes.isEmpty()
                ? metadataRepository.listSingleModelCodes() : requestedCodes;
        List<Map<String, Object>> list = new ArrayList<>();
        for (String code : codes) {
            if (code == null || code.isBlank()) {
                continue;
            }
            metadataRepository.findSingleModel(code.trim()).ifPresent(meta -> list.add(toModelConfig(meta)));
        }
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("size", list.size());
        response.put("list", list);
        return response;
    }

    public Map<String, Object> getAllDbConnList(Map<String, Object> request) {
        String dataSourceId = firstText(request, "dataSourceId", "data_source_id", "seqNo");
        List<MetaConnection> connections = new ArrayList<>();
        if (dataSourceId != null && !metadataRepository.listDataSources().isEmpty()) {
            metadataRepository.findDataSource(dataSourceId.trim())
                    .ifPresent(config -> connections.add(toConnection(config)));
        } else {
            metadataRepository.listDataSources().forEach(config -> connections.add(toConnection(config)));
        }
        List<Map<String, Object>> list = connections.stream().map(MetaConnection::toMap).toList();
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("size", list.size());
        response.put("list", list);
        return response;
    }

    public Map<String, Object> getUserPortList(Map<String, Object> request) {
        // Legacy endpoint kept alive for compatibility; port permissions are resolved by the
        // unified middleware later (Phase 2 auth), so this facade returns an explicit empty list.
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("size", 0);
        response.put("list", List.of());
        return response;
    }

    public Map<String, Object> handleExportStatusUpdate(Map<String, Object> request) {
        Map<String, Object> body = request == null ? Map.of() : request;
        Instant start = Instant.now();
        String taskId = firstText(body, "taskId", "TASK_ID");
        String statusRaw = firstText(body, "status", "STATUS");
        boolean success = false;
        String errorMessage = null;
        try {
            if (taskId == null || taskId.isBlank() || statusRaw == null || statusRaw.isBlank()) {
                throw new PlatformException(ErrorCode.INVALID_PARAMETER, "taskId 和 status 不能为空");
            }
            String status = statusRaw.trim().toUpperCase(Locale.ROOT);
            ExportTaskRow existing = findExportTask(taskId);
            if (existing == null) {
                throw new PlatformException(ErrorCode.INVALID_PARAMETER, "导出任务不存在: " + taskId);
            }
            if ("SUCCESS".equals(existing.status())) {
                success = true;
                return result(taskId, "SUCCESS", true);
            }
            switch (status) {
                case "SUCCESS" -> {
                    String reusltFile = firstText(body, "reusltFile", "resultFile");
                    if (reusltFile == null || reusltFile.isBlank()) {
                        throw new PlatformException(ErrorCode.INVALID_PARAMETER, "SUCCESS 回调缺少 REUSLT_FILE");
                    }
                    String fileName = firstText(body, "fileName");
                    if (fileName == null || fileName.isBlank()) {
                        fileName = extractFileName(reusltFile);
                    }
                    long fileByteSize = longValue(body, "fileByteSize", 0L);
                    String fileSize = firstText(body, "fileSize");
                    long totalRows = longValue(body, "totalRows", 0L);
                    long exportDurationMs = longValue(body, "exportDurationMs", 0L);
                    String fileType = firstText(body, "fileType");
                    if (fileType == null || fileType.isBlank()) {
                        fileType = existing.fileType() == null || existing.fileType().isBlank()
                                ? "XLSX" : existing.fileType();
                    }
                    String workerNode = firstText(body, "workerNode");
                    int updated = updateExportSuccess(taskId, existing.lockVersion(), reusltFile, fileName,
                            fileByteSize, fileSize, totalRows, exportDurationMs, fileType, workerNode);
                    if (updated != 1) {
                        ExportTaskRow latest = findExportTask(taskId);
                        if (latest != null && "SUCCESS".equals(latest.status())) {
                            success = true;
                            return result(taskId, "SUCCESS", true);
                        }
                        throw new PlatformException(ErrorCode.INVALID_PARAMETER, "导出任务状态更新冲突");
                    }
                    asyncAdapter.completeExportTask(taskId, true, null, null, reusltFile);
                    success = true;
                    return result(taskId, "SUCCESS", false);
                }
                case "FAILED" -> {
                    if ("FAILED".equals(existing.status())) {
                        success = true;
                        return result(taskId, "FAILED", true);
                    }
                    if ("CANCELLED".equals(existing.status())) {
                        throw new PlatformException(ErrorCode.INVALID_PARAMETER, "已取消任务不允许更新为失败状态");
                    }
                    String errorCode = firstText(body, "errorCode");
                    errorMessage = firstText(body, "errorMessage");
                    int updated = updateExportFailure(taskId, existing.lockVersion(), "FAILED",
                            errorCode, sanitizer.sanitizeMessage(truncate(errorMessage, 2000)));
                    if (updated != 1) {
                        throw new PlatformException(ErrorCode.INVALID_PARAMETER, "当前状态不允许更新为 FAILED");
                    }
                    asyncAdapter.completeExportTask(taskId, false, errorCode,
                            sanitizer.sanitizeMessage(truncate(errorMessage, 2000)), null);
                    success = true;
                    return result(taskId, "FAILED", false);
                }
                case "CANCELLED" -> {
                    if ("CANCELLED".equals(existing.status())) {
                        success = true;
                        return result(taskId, "CANCELLED", true);
                    }
                    String errorCode = firstText(body, "errorCode");
                    errorMessage = firstText(body, "errorMessage");
                    int updated = updateExportFailure(taskId, existing.lockVersion(), "CANCELLED",
                            errorCode, sanitizer.sanitizeMessage(truncate(errorMessage, 2000)));
                    if (updated != 1) {
                        throw new PlatformException(ErrorCode.INVALID_PARAMETER, "当前状态不允许更新为 CANCELLED");
                    }
                    asyncAdapter.completeExportTask(taskId, false, errorCode == null ? "50003" : errorCode,
                            sanitizer.sanitizeMessage(truncate(errorMessage, 2000)), null);
                    success = true;
                    return result(taskId, "CANCELLED", false);
                }
                default -> throw new PlatformException(ErrorCode.INVALID_PARAMETER,
                        "Python 回调不允许更新为状态: " + status);
            }
        } finally {
            interfaceLogWriter.write(new InterfaceLogWriter.LogEntry(
                    success, start, Instant.now(),
                    success ? null : sanitizer.sanitizeMessage(errorMessage),
                    "fin-callback", taskId, 0L, "EXPORT", body));
        }
    }

    private Map<String, Object> result(String taskId, String status, boolean idempotent) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("taskId", taskId);
        result.put("status", status);
        result.put("idempotent", idempotent);
        return result;
    }

    private ExportTaskRow findExportTask(String taskId) {
        String sql = "SELECT STATUS, LOCK_VERSION, FILE_TYPE FROM export_task "
                + "WHERE TASK_ID = ? AND DEL_FLAG = 0";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, taskId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return new ExportTaskRow(rs.getString("STATUS"), rs.getLong("LOCK_VERSION"),
                            rs.getString("FILE_TYPE"));
                }
                return null;
            }
        } catch (SQLException ex) {
            throw new PlatformException(ErrorCode.SYSTEM_ERROR, "读取 export_task 失败: " + ex.getMessage(), ex);
        }
    }

    private int updateExportSuccess(String taskId, long lockVersion, String reusltFile, String fileName,
                                    long fileByteSize, String fileSize, long totalRows,
                                    long exportDurationMs, String fileType, String workerNode) {
        String sql = "UPDATE export_task SET STATUS = 'SUCCESS', REUSLT_FILE = ?, FILE_NAME = ?, "
                + "FILE_BYTE_SIZE = ?, FILE_SIZE = ?, TOTAL_ROWS = ?, EXPORT_DURATION_MS = ?, "
                + "FILE_TYPE = ?, WORKER_NODE = COALESCE(?, WORKER_NODE), ERROR_CODE = NULL, "
                + "ERROR_MESSAGE = NULL, UPDATE_TIME = ?, LOCK_VERSION = LOCK_VERSION + 1 "
                + "WHERE TASK_ID = ? AND LOCK_VERSION = ? AND DEL_FLAG = 0 AND STATUS <> 'SUCCESS'";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, reusltFile);
            ps.setString(2, fileName);
            ps.setLong(3, fileByteSize);
            ps.setString(4, fileSize);
            ps.setLong(5, totalRows);
            ps.setLong(6, exportDurationMs);
            ps.setString(7, fileType);
            ps.setString(8, workerNode);
            ps.setTimestamp(9, Timestamp.from(Instant.now()));
            ps.setString(10, taskId);
            ps.setLong(11, lockVersion);
            return ps.executeUpdate();
        } catch (SQLException ex) {
            throw new PlatformException(ErrorCode.SYSTEM_ERROR, "更新 export_task 失败: " + ex.getMessage(), ex);
        }
    }

    private int updateExportFailure(String taskId, long lockVersion, String status,
                                    String errorCode, String errorMessage) {
        String sql = "UPDATE export_task SET STATUS = ?, ERROR_CODE = ?, ERROR_MESSAGE = ?, "
                + "UPDATE_TIME = ?, LOCK_VERSION = LOCK_VERSION + 1 "
                + "WHERE TASK_ID = ? AND LOCK_VERSION = ? AND DEL_FLAG = 0 AND STATUS <> 'SUCCESS'";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, status);
            ps.setString(2, errorCode);
            ps.setString(3, errorMessage);
            ps.setTimestamp(4, Timestamp.from(Instant.now()));
            ps.setString(5, taskId);
            ps.setLong(6, lockVersion);
            return ps.executeUpdate();
        } catch (SQLException ex) {
            throw new PlatformException(ErrorCode.SYSTEM_ERROR, "更新 export_task 失败: " + ex.getMessage(), ex);
        }
    }

    private Map<String, Object> toModelConfig(MetadataRepository.SingleModelMeta meta) {
        Map<String, Object> config = new LinkedHashMap<>();
        if (meta.readInfo() != null) {
            Map<String, Object> readInfo = new LinkedHashMap<>();
            readInfo.put("readInfoId", meta.readInfo().readInfoId());
            readInfo.put("dataSourceId", meta.readInfo().dataSourceId());
            readInfo.put("dbType", meta.readInfo().dbType());
            readInfo.put("sql", meta.readInfo().sql());
            config.put("readInfo", readInfo);
        } else {
            config.put("readInfo", null);
        }
        List<Map<String, Object>> appFields = new ArrayList<>();
        for (MetadataRepository.FieldMeta field : meta.fields()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("key", field.key());
            item.put("label", field.alias() == null ? field.label() : field.alias());
            item.put("labelId", field.key());
            item.put("labelType", field.type());
            item.put("labelDesc", field.desc());
            item.put("labelHide", field.hide());
            item.put("backFunc", field.backFunc());
            appFields.add(item);
        }
        config.put("appFields", appFields);
        List<Map<String, Object>> appParamList = new ArrayList<>();
        for (MetadataRepository.ParamMeta param : meta.params()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("param", param.param());
            item.put("desc", param.desc());
            item.put("paramType", param.paramType());
            item.put("criteriaLeft", param.criteriaLeft());
            item.put("calcMethod", param.calcMethod());
            item.put("defaultValue", param.defaultValue());
            item.put("mustNotEmpty", param.mustNotEmpty());
            appParamList.add(item);
        }
        config.put("appParamList", appParamList);
        config.put("mdParamList", appParamList);
        config.put("appGroupList", List.of());
        config.put("sortByList", List.of());
        config.put("writeInfo", null);
        config.put("appType", null);

        Map<String, Object> item = new LinkedHashMap<>();
        item.put("modelCode", meta.modelCode());
        item.put("classInfoId", meta.classInfoId());
        item.put("modelName", meta.modelName());
        item.put("modelDesc", meta.modelDesc());
        item.put("modelType", meta.modelType());
        item.put("readDbType", meta.readDbType());
        item.put("writeDbType", meta.writeDbType());
        item.put("supportAppendCriteria", meta.appendCriteria());
        item.put("config", config);
        return item;
    }

    private MetaConnection toConnection(com.jxdatamid.spi.dialect.DataSourceConfig config) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("seqNo", config.dataSourceId());
        map.put("dataSourceId", config.dataSourceId());
        map.put("dataSourceName", config.name());
        map.put("dbType", config.type() == null ? "" : config.type().name());
        map.put("dbUrl", config.jdbcUrl());
        map.put("jdbcUrl", config.jdbcUrl());
        map.put("user", config.username());
        map.put("username", config.username());
        // Never echo plaintext credentials to legacy callers or logs.
        map.put("password", "***");
        map.put("maxConnections", config.maxConnections());
        map.put("minConnections", config.minConnections());
        return new MetaConnection(map);
    }

    private static List<String> extractStringList(Map<String, Object> body, String... keys) {
        if (body == null) {
            return List.of();
        }
        for (String key : keys) {
            Object value = body.get(key);
            if (value instanceof List<?> list) {
                List<String> result = new ArrayList<>();
                for (Object item : list) {
                    if (item != null && !String.valueOf(item).isBlank()) {
                        result.add(String.valueOf(item));
                    }
                }
                return result;
            }
            if (value instanceof String text && !text.isBlank()) {
                List<String> result = new ArrayList<>();
                for (String part : text.split(",")) {
                    if (!part.isBlank()) {
                        result.add(part.trim());
                    }
                }
                return result;
            }
        }
        return List.of();
    }

    private static String firstText(Map<String, Object> body, String... keys) {
        if (body == null) {
            return null;
        }
        for (String key : keys) {
            Object value = body.get(key);
            if (value != null) {
                String text = String.valueOf(value);
                if (!text.isBlank()) {
                    return text;
                }
            }
        }
        return null;
    }

    private static long longValue(Map<String, Object> body, String key, long defaultValue) {
        Object value = body == null ? null : body.get(key);
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value != null) {
            try {
                return Long.parseLong(String.valueOf(value).trim());
            } catch (NumberFormatException ignored) {
                return defaultValue;
            }
        }
        return defaultValue;
    }

    private static String extractFileName(String path) {
        int index = Math.max(path.lastIndexOf('/'), path.lastIndexOf('\\'));
        return index >= 0 ? path.substring(index + 1) : path;
    }

    private static String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }

    private record ExportTaskRow(String status, long lockVersion, String fileType) {
    }

    private record MetaConnection(Map<String, Object> values) {
        Map<String, Object> toMap() {
            return values;
        }
    }
}
