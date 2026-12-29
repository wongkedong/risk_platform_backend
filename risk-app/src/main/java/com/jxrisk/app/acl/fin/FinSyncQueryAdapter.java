package com.jxrisk.app.acl.fin;

import com.jxrisk.app.acl.config.AclProperties;
import com.jxrisk.app.acl.log.InterfaceLogWriter;
import com.jxrisk.app.acl.log.SensitiveLogSanitizer;
import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.ext.api.ErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Synchronous {@code getPyResult} adapter pinned to the fin-online pool.
 * Reads cjc_view.VIEW_NAME/VIEW_PARAMS and tm_sys_parameter(TICM-ZT), normalizes the response,
 * enforces the online row limit and writes sanitized rows to {@code jxd_interfacelog}.
 */
@Component
public class FinSyncQueryAdapter {

    private static final Logger log = LoggerFactory.getLogger(FinSyncQueryAdapter.class);

    private final AclProperties properties;
    private final FinNodeRouter nodeRouter;
    private final FinHttpClient httpClient;
    private final FinProtocolNormalizer normalizer;
    private final FinMetadataRepository metadataRepository;
    private final InterfaceLogWriter interfaceLogWriter;
    private final SensitiveLogSanitizer sanitizer;

    public FinSyncQueryAdapter(AclProperties properties,
                               FinNodeRouter nodeRouter,
                               FinHttpClient httpClient,
                               FinProtocolNormalizer normalizer,
                               FinMetadataRepository metadataRepository,
                               InterfaceLogWriter interfaceLogWriter,
                               SensitiveLogSanitizer sanitizer) {
        this.properties = properties;
        this.nodeRouter = nodeRouter;
        this.httpClient = httpClient;
        this.normalizer = normalizer;
        this.metadataRepository = metadataRepository;
        this.interfaceLogWriter = interfaceLogWriter;
        this.sanitizer = sanitizer;
    }

    public boolean isExportRequest(FinPyResultRequest request) {
        if (request == null) {
            return false;
        }
        if (nodeRouter.hasExportFlag(request.rawFlags())
                || nodeRouter.hasExportFlag(request.paramMaps())
                || nodeRouter.hasExportFlag(request.param())) {
            return true;
        }
        return "1".equals(String.valueOf(request.rawFlags().get("exportFlag")));
    }

    public Map<String, Object> getPyResult(FinPyResultRequest request, String operator) {
        if (request == null || request.resource() == null || request.resource().isBlank()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "resource 不能为空");
        }
        Instant start = Instant.now();
        Map<String, Object> logPayload = buildLogPayload(request, operator);
        log.info("ACL fin getPyResult request={}", sanitizer.sanitize(logPayload));
        try {
            PyInvocation invocation = buildInvocation(request, false, null);
            FinNodeRouter.FinRoute route = nodeRouter.onlineRoute(invocation.endpoint(), invocation.flagsMap());
            boolean cacheEnabled = metadataRepository.isCtiCacheEnabled();

            FinHttpClient.HttpResult httpResult;
            nodeRouter.acquirePermit(FinNodeRouter.FinGroup.ONLINE, route.timeout());
            try {
                httpResult = httpClient.postJson(route.node(), invocation.endpoint(),
                        invocation.pyParams(), route.timeout());
            } finally {
                nodeRouter.releasePermit(FinNodeRouter.FinGroup.ONLINE);
            }

            FinProtocolNormalizer.NormalizedFinResult normalized = normalizer.normalize(httpResult.body());
            long maxRows = properties.getFin().getOnline().getMaxRows();
            if (maxRows > 0 && (normalized.records() > maxRows || normalized.rowCount() > maxRows)) {
                throw new PlatformException(ErrorCode.INVALID_PARAMETER,
                        "在线查询结果行数超过上限(" + maxRows + ")，请改用异步导出");
            }
            Map<String, Object> response = new LinkedHashMap<>(normalized.toResponseMap());
            response.put("cacheEnabled", cacheEnabled);

            Instant end = Instant.now();
            interfaceLogWriter.write(new InterfaceLogWriter.LogEntry(
                    true, start, end, null, operator, request.resource(),
                    normalized.records(), "API", logPayload));
            log.info("ACL fin getPyResult success resource={} records={} route={} durationMs={}",
                    request.resource(), normalized.records(), route.group(), end.toEpochMilli() - start.toEpochMilli());
            return response;
        } catch (RuntimeException ex) {
            Instant end = Instant.now();
            ErrorCode errorCode = ex instanceof PlatformException pe
                    ? pe.errorCode() : ErrorCode.SYSTEM_ERROR;
            String safeMessage = sanitizer.sanitizeMessage(ex.getMessage());
            interfaceLogWriter.write(new InterfaceLogWriter.LogEntry(
                    false, start, end, errorCode.code() + " " + safeMessage, operator, request.resource(),
                    0L, "API", logPayload));
            log.warn("ACL fin getPyResult failed resource={} errorCode={} error={} durationMs={}",
                    request.resource(),
                    errorCode.code(),
                    safeMessage,
                    end.toEpochMilli() - start.toEpochMilli());
            throw ex;
        }
    }

    public PyInvocation buildInvocation(FinPyResultRequest request, boolean export, String taskId) {
        FinMetadataRepository.ViewDefinition view = metadataRepository.readView(request.resource());
        Map<String, Object> config = new LinkedHashMap<>(view.config());
        String appType = config.get("appType") == null ? null : String.valueOf(config.get("appType"));

        Map<String, Object> params = new LinkedHashMap<>();
        Map<String, Object> sourceParams = request.paramMaps().isEmpty() ? request.param() : request.paramMaps();
        sourceParams.forEach((key, value) -> {
            if (key != null && value != null) {
                params.put(key, value);
            }
        });
        if (!export && request.rownum() != null && request.rownum() != 0) {
            params.put("page", request.startrow() == null ? 0 : request.startrow());
            params.put("length", request.rownum());
        }
        if ("PYTHON".equalsIgnoreCase(appType)) {
            Object appApi = config.get("appApi");
            if (appApi != null && !params.containsKey("indClassName")) {
                params.put("indClassName", appApi);
            }
        }
        if (export) {
            if (taskId != null && !taskId.isBlank()) {
                params.put("taskId", taskId);
            }
            params.put("is_async_export", Boolean.TRUE);
            params.put("isExport", Boolean.TRUE);
            if (!params.containsKey("file_type")) {
                params.put("file_type", request.fileType() == null || request.fileType().isBlank()
                        ? "XLSX" : request.fileType().toUpperCase(Locale.ROOT));
            }
            if (!params.containsKey("export_name")) {
                params.put("export_name", request.exportName() == null || request.exportName().isBlank()
                        ? request.resource() : request.exportName());
            }
            if (!params.containsKey("download_directly")) {
                params.put("download_directly", Boolean.FALSE);
            }
        }

        Map<String, Object> pyParams = new LinkedHashMap<>();
        pyParams.put("apiName", request.resource());
        pyParams.put("resource", request.resource());
        if (appType != null && !appType.isBlank()) {
            pyParams.put("appType", appType);
        }
        String apiCallType = request.apiCallType() != null && !request.apiCallType().isBlank()
                ? request.apiCallType() : textOrNull(config.get("apiCallType"));
        if (apiCallType != null && !apiCallType.isBlank()) {
            pyParams.put("apiCallType", apiCallType);
        }
        pyParams.put("config", config);
        pyParams.put("param", params);

        String endpoint;
        if ("CST_RPT".equalsIgnoreCase(apiCallType)) {
            endpoint = "/ext_tool/run_api_report";
        } else if ("PYTHON".equalsIgnoreCase(appType)) {
            endpoint = "/robot_tool/query_ind_class";
        } else {
            endpoint = "/robot_tool/query_ind_libs";
        }

        Map<String, Object> flags = new LinkedHashMap<>();
        flags.putAll(request.rawFlags());
        flags.put("paramMaps", request.paramMaps());
        flags.put("param", params);
        if (export) {
            flags.put("is_async_export", Boolean.TRUE);
        }
        return new PyInvocation(endpoint, pyParams, flags, view);
    }

    private Map<String, Object> buildLogPayload(FinPyResultRequest request, String operator) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("resource", request.resource());
        payload.put("paramMaps", request.paramMaps());
        if (!request.param().isEmpty()) {
            payload.put("param", request.param());
        }
        if (request.apiCallType() != null) {
            payload.put("apiCallType", request.apiCallType());
        }
        if (request.startrow() != null) {
            payload.put("startrow", request.startrow());
        }
        if (request.rownum() != null) {
            payload.put("rownum", request.rownum());
        }
        payload.put("operator", operator);
        return payload;
    }

    private static String textOrNull(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    public record PyInvocation(String endpoint,
                               Map<String, Object> pyParams,
                               Map<String, Object> flagsMap,
                               FinMetadataRepository.ViewDefinition view) {
    }
}
