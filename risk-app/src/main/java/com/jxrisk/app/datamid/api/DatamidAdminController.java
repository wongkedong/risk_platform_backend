package com.jxrisk.app.datamid.api;

import com.jxdatamid.spi.dialect.DataSourceConfig;
import com.jxdatamid.spi.etl.EtlWholeTaskSpi;
import com.jxdatamid.spi.model.ExecutionContext;
import com.jxdatamid.spi.model.PluginDescriptor;
import com.jxrisk.app.datamid.datasource.DataSourceRegistry;
import com.jxrisk.app.datamid.etl.EtlPipelineOrchestrator;
import com.jxrisk.app.datamid.model.MetadataRepository;
import com.jxrisk.app.datamid.plugin.DualSourcePluginManager;
import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.app.platform.cache.CacheInvalidationService;
import com.jxrisk.ext.api.ApiResponse;
import com.jxrisk.ext.api.ErrorCode;
import jakarta.annotation.PreDestroy;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.env.Environment;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.sql.DataSource;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Data-mid operations/admin endpoints consumed by the {@code datamid-admin} console:
 * datasource inspection/connectivity test, model metadata inspection, ETL plugin diagnostics
 * and trigger, ETL logs and cache invalidation audit/manual eviction.
 */
@RestController
@RequestMapping("/api/v1/admin")
@PreAuthorize("hasRole('ADMIN') or hasAuthority('datamid:admin:view')")
public class DatamidAdminController {

    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter TS_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 200;

    private final MetadataRepository metadataRepository;
    private final DataSourceRegistry dataSourceRegistry;
    private final CacheInvalidationService cacheInvalidationService;
    private final DualSourcePluginManager pluginManager;
    private final EtlPipelineOrchestrator etlOrchestrator;
    private final JdbcTemplate aclJdbc;

    public DatamidAdminController(MetadataRepository metadataRepository,
                                  DataSourceRegistry dataSourceRegistry,
                                  CacheInvalidationService cacheInvalidationService,
                                  @Qualifier("aclDataSource") DataSource aclDataSource,
                                  Environment environment) {
        this.metadataRepository = metadataRepository;
        this.dataSourceRegistry = dataSourceRegistry;
        this.cacheInvalidationService = cacheInvalidationService;
        String pluginDir = environment.getProperty(DualSourcePluginManager.PLUGIN_DIR_PROPERTY,
                DualSourcePluginManager.DEFAULT_PLUGIN_DIR);
        Path path = pluginDir == null || pluginDir.isBlank()
                ? Paths.get(DualSourcePluginManager.DEFAULT_PLUGIN_DIR) : Paths.get(pluginDir);
        this.pluginManager = new DualSourcePluginManager(path);
        this.etlOrchestrator = new EtlPipelineOrchestrator(cacheInvalidationService, pluginManager, null);
        this.aclJdbc = new JdbcTemplate(aclDataSource);
    }

    @PreDestroy
    public void close() {
        pluginManager.close();
    }

    // ------------------------------------------------------------------ datasources

    @GetMapping("/datasources")
    public ApiResponse<List<DatasourceView>> listDataSources(HttpServletRequest request) {
        List<DatasourceView> views = new ArrayList<>();
        for (DataSourceConfig config : metadataRepository.listDataSources()) {
            views.add(new DatasourceView(
                    config.dataSourceId(),
                    config.dataSourceId(),
                    config.name(),
                    config.type() == null ? null : config.type().name(),
                    config.jdbcUrl(),
                    config.username(),
                    config.maxConnections(),
                    config.minConnections(),
                    config.readOnly(),
                    config.secretRef() != null && !config.secretRef().isBlank()));
        }
        return ApiResponse.ok(List.copyOf(views), traceId(request), request.getRequestURI());
    }

    @PostMapping("/datasources/{id}/test")
    public ApiResponse<Map<String, Object>> testDataSource(@PathVariable("id") String id,
                                                           HttpServletRequest request) {
        long startNanos = System.nanoTime();
        boolean reachable;
        String message = null;
        try {
            reachable = dataSourceRegistry.testConnection(id);
        } catch (PlatformException ex) {
            if (ex.errorCode() == ErrorCode.INVALID_PARAMETER) {
                throw ex;
            }
            reachable = false;
            message = ex.getMessage();
        } catch (RuntimeException ex) {
            reachable = false;
            message = ex.getMessage();
        }
        long latencyMs = (System.nanoTime() - startNanos) / 1_000_000L;
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("dataSourceId", id);
        body.put("reachable", reachable);
        body.put("success", reachable);
        body.put("latencyMs", latencyMs);
        body.put("testedAt", Instant.now().toString());
        if (message != null) {
            body.put("message", message);
        }
        return ApiResponse.ok(body, traceId(request), request.getRequestURI());
    }

    // ------------------------------------------------------------------ models

    @GetMapping("/models")
    public ApiResponse<Map<String, Object>> listModels(
            @RequestParam(value = "page", required = false, defaultValue = "1") int page,
            @RequestParam(value = "pageSize", required = false, defaultValue = "20") int pageSize,
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "type", required = false) String type,
            HttpServletRequest request) {
        List<MetadataRepository.ModelSummary> summaries = new ArrayList<>();
        summaries.addAll(metadataRepository.listSingleModelSummaries());
        summaries.addAll(metadataRepository.listCompositeModelSummaries());
        String normalizedKeyword = keyword == null ? null : keyword.trim().toLowerCase(Locale.ROOT);
        String normalizedType = type == null ? null : type.trim().toLowerCase(Locale.ROOT);
        List<MetadataRepository.ModelSummary> filtered = summaries.stream()
                .filter(m -> {
                    if (normalizedType != null && !normalizedType.isBlank()) {
                        String kind = m.modelKind() == null ? "" : m.modelKind().toLowerCase(Locale.ROOT);
                        boolean match = switch (normalizedType) {
                            case "single", "unit" -> "single".equals(kind);
                            case "composite", "dubbo" -> "composite".equals(kind);
                            default -> kind.equals(normalizedType);
                        };
                        if (!match) {
                            return false;
                        }
                    }
                    if (normalizedKeyword == null || normalizedKeyword.isBlank()) {
                        return true;
                    }
                    String code = m.modelCode() == null ? "" : m.modelCode().toLowerCase(Locale.ROOT);
                    String name = m.modelName() == null ? "" : m.modelName().toLowerCase(Locale.ROOT);
                    return code.contains(normalizedKeyword) || name.contains(normalizedKeyword);
                })
                .sorted(Comparator.comparing(m -> m.modelCode() == null ? "" : m.modelCode()))
                .toList();
        int safePage = Math.max(1, page);
        int safeSize = normalizePageSize(pageSize);
        int total = filtered.size();
        int from = Math.min((safePage - 1) * safeSize, total);
        int to = Math.min(from + safeSize, total);
        return ApiResponse.ok(pageBody(filtered.subList(from, to), total, safePage, safeSize),
                traceId(request), request.getRequestURI());
    }

    @GetMapping("/models/{modelCode}")
    public ApiResponse<Map<String, Object>> getModel(@PathVariable("modelCode") String modelCode,
                                                     HttpServletRequest request) {
        Optional<MetadataRepository.SingleModelMeta> single = metadataRepository.findSingleModel(modelCode);
        if (single.isPresent()) {
            MetadataRepository.SingleModelMeta meta = single.get();
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("modelKind", "SINGLE");
            body.put("modelCode", meta.modelCode());
            body.put("classInfoId", meta.classInfoId());
            body.put("modelName", meta.modelName());
            body.put("modelDesc", meta.modelDesc());
            body.put("modelType", meta.modelType());
            body.put("readDbType", meta.readDbType());
            body.put("writeDbType", meta.writeDbType());
            body.put("appendCriteria", meta.appendCriteria());
            body.put("readInfo", meta.readInfo());
            body.put("fields", meta.fields());
            body.put("params", meta.params());
            return ApiResponse.ok(body, traceId(request), request.getRequestURI());
        }
        Optional<MetadataRepository.CompositeModelMeta> composite = metadataRepository.findCompositeModel(modelCode);
        if (composite.isPresent()) {
            MetadataRepository.CompositeModelMeta meta = composite.get();
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("modelKind", "COMPOSITE");
            body.put("modelCode", meta.modelCode());
            body.put("classInfoId", meta.classInfoId());
            body.put("modelName", meta.modelName());
            body.put("modelDesc", meta.modelDesc());
            body.put("indLevel", meta.indLevel());
            body.put("fields", meta.fields());
            body.put("params", meta.params());
            body.put("joins", meta.joins());
            return ApiResponse.ok(body, traceId(request), request.getRequestURI());
        }
        throw new PlatformException(ErrorCode.MODEL_NOT_FOUND, "模型不存在: " + modelCode);
    }

    // ------------------------------------------------------------------ plugins & ETL

    @GetMapping("/plugins")
    public ApiResponse<Map<String, Object>> listPlugins(HttpServletRequest request) {
        List<Map<String, Object>> plugins = new ArrayList<>();
        List<Map<String, Object>> conflicts = new ArrayList<>();
        String loadError = null;
        try {
            for (PluginDescriptor descriptor : pluginManager.descriptors()) {
                plugins.add(pluginView(descriptor));
            }
        } catch (DualSourcePluginManager.PluginConflictException ex) {
            Map<String, Object> conflict = new LinkedHashMap<>();
            conflict.put("pluginId", ex.pluginId());
            conflict.put("message", ex.getMessage());
            conflict.put("firstLocation", ex.firstLocation());
            conflict.put("secondLocation", ex.secondLocation());
            conflict.put("firstVersion", ex.firstVersion());
            conflict.put("secondVersion", ex.secondVersion());
            conflict.put("conflictLocations", ex.conflictLocations());
            conflicts.add(conflict);
        } catch (RuntimeException ex) {
            loadError = ex.getMessage();
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("plugins", plugins);
        body.put("total", plugins.size());
        body.put("conflicts", conflicts);
        body.put("pluginDir", pluginManager.pluginDir().toAbsolutePath().normalize().toString());
        if (loadError != null) {
            body.put("loadError", loadError);
        }
        return ApiResponse.ok(body, traceId(request), request.getRequestURI());
    }

    @PostMapping("/etl/{pluginId}/trigger")
    public ApiResponse<Map<String, Object>> triggerEtl(@PathVariable("pluginId") String pluginId,
                                                       @RequestBody(required = false) Map<String, Object> body,
                                                       HttpServletRequest request) {
        Map<String, Object> payload = body == null ? Map.of() : body;
        if (!pluginManager.hasPlugin(pluginId)) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "ETL 插件不存在: " + pluginId);
        }
        Object plugin = pluginManager.findPlugin(pluginId).orElse(null);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("pluginId", pluginId);
        if (plugin instanceof EtlWholeTaskSpi wholeTask) {
            String taskId = text(payload, "taskId");
            if (taskId == null || taskId.isBlank()) {
                taskId = UUID.randomUUID().toString();
            }
            ExecutionContext context = buildContext(payload, taskId);
            EtlWholeTaskSpi.WholeTaskResult wholeResult = wholeTask.execute(
                    new EtlWholeTaskSpi.WholeTaskRequest(
                            text(payload, "inputRef", "sourceRef"),
                            text(payload, "outputRef", "targetRef", "targetTable"),
                            context,
                            asMap(payload, "options", "readerOptions")));
            result.put("taskId", taskId);
            result.put("executed", true);
            result.put("result", wholeResult);
            return ApiResponse.ok(result, traceId(request), request.getRequestURI());
        }
        boolean etlComponent = pluginManager.findReader(pluginId).isPresent()
                || pluginManager.findProcessor(pluginId).isPresent()
                || pluginManager.findWriter(pluginId).isPresent();
        if (!etlComponent) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "该插件不支持手工触发: " + pluginId);
        }
        String taskId = text(payload, "taskId");
        if (taskId == null || taskId.isBlank()) {
            taskId = UUID.randomUUID().toString();
        }
        String readerId = text(payload, "readerId");
        if (readerId == null && pluginManager.findReader(pluginId).isPresent()) {
            readerId = pluginId;
        }
        if (readerId == null) {
            readerId = "jdbc-chunk-reader";
        }
        String processorId = text(payload, "processorId");
        if (processorId == null && pluginManager.findProcessor(pluginId).isPresent()) {
            processorId = pluginId;
        }
        if (processorId == null) {
            processorId = "dwd-ast-info-processor";
        }
        String writerId = text(payload, "writerId");
        if (writerId == null && pluginManager.findWriter(pluginId).isPresent()) {
            writerId = pluginId;
        }
        if (writerId == null) {
            writerId = "clickhouse-idempotent-writer";
        }
        EtlPipelineOrchestrator.EtlPipelineRequest pipelineRequest = EtlPipelineOrchestrator.EtlPipelineRequest.builder()
                .taskId(taskId)
                .dataSourceId(text(payload, "dataSourceId"))
                .readerId(readerId)
                .processorId(processorId)
                .writerId(writerId)
                .context(buildContext(payload, taskId))
                .sourceRef(text(payload, "sourceRef", "sourceTable"))
                .targetTable(text(payload, "targetTable", "targetRef"))
                .targetRef(text(payload, "targetRef", "targetTable"))
                .chunkSize(intValue(payload, "chunkSize", 0))
                .maxRecords(longValue(payload, "maxRecords", 0L))
                .readerOptions(asMap(payload, "readerOptions"))
                .processorOptions(asMap(payload, "processorOptions"))
                .writerOptions(asMap(payload, "writerOptions"))
                .build();
        EtlPipelineOrchestrator.EtlRunResult runResult = etlOrchestrator.execute(pipelineRequest);
        result.put("taskId", taskId);
        result.put("executed", true);
        result.put("result", runResult);
        return ApiResponse.ok(result, traceId(request), request.getRequestURI());
    }

    @GetMapping("/etl/logs")
    public ApiResponse<Map<String, Object>> etlLogs(
            @RequestParam(value = "page", required = false, defaultValue = "1") int page,
            @RequestParam(value = "pageSize", required = false, defaultValue = "20") int pageSize,
            HttpServletRequest request) {
        List<EtlLogView> logs = new ArrayList<>();
        logs.addAll(readAdptLogs());
        logs.addAll(readAclTaskLogs());
        logs.sort(Comparator
                .comparing((EtlLogView log) -> log.startedAt() == null ? "" : log.startedAt())
                .reversed()
                .thenComparing(log -> log.logId() == null ? "" : log.logId()));
        int safePage = Math.max(1, page);
        int safeSize = normalizePageSize(pageSize);
        int total = logs.size();
        int from = Math.min((safePage - 1) * safeSize, total);
        int to = Math.min(from + safeSize, total);
        return ApiResponse.ok(pageBody(logs.subList(from, to), total, safePage, safeSize),
                traceId(request), request.getRequestURI());
    }

    private List<EtlLogView> readAdptLogs() {
        String sql = "SELECT ID, CURSTATUS, STARTTIME, ENDTIME, ERRORMSG, SUCCESSNUM, FAILEDNUM, "
                + "SOURCEID, INSTANCE_ID, resultFlag FROM adpt_interfacelog ORDER BY ID DESC";
        try {
            return aclJdbc.query(sql, (rs, rowNum) -> {
                boolean success = rs.getBoolean("resultFlag");
                Object status = rs.getObject("CURSTATUS");
                return new EtlLogView(
                        rs.getString("ID"),
                        "ADPT_INTERFACELOG",
                        rs.getString("INSTANCE_ID"),
                        "adpt_interfacelog",
                        null,
                        success ? "SUCCESS" : (status == null ? "UNKNOWN" : String.valueOf(status)),
                        null,
                        formatTimestamp(rs.getTimestamp("STARTTIME")),
                        formatTimestamp(rs.getTimestamp("ENDTIME")),
                        nullableLong(rs.getObject("SUCCESSNUM")),
                        nullableLong(rs.getObject("FAILEDNUM")),
                        null,
                        rs.getString("ERRORMSG"),
                        rs.getString("INSTANCE_ID"));
            });
        } catch (DataAccessException ex) {
            return List.of();
        }
    }

    private List<EtlLogView> readAclTaskLogs() {
        String sql = "SELECT task_id, queue_name, task_type, state, progress_percent, error_code, "
                + "error_message, created_at, updated_at FROM jx_acl_task ORDER BY created_at DESC";
        try {
            return aclJdbc.query(sql, (rs, rowNum) -> new EtlLogView(
                    rs.getString("task_id"),
                    "JX_ACL_TASK",
                    rs.getString("task_id"),
                    rs.getString("queue_name"),
                    rs.getString("task_type"),
                    rs.getString("state"),
                    rs.getObject("progress_percent") == null
                            ? null : ((Number) rs.getObject("progress_percent")).intValue(),
                    formatTimestamp(rs.getTimestamp("created_at")),
                    formatTimestamp(rs.getTimestamp("updated_at")),
                    null,
                    null,
                    rs.getString("error_code"),
                    rs.getString("error_message"),
                    null));
        } catch (DataAccessException ex) {
            return List.of();
        }
    }

    // ------------------------------------------------------------------ cache audit

    @GetMapping("/cache/invalidation-logs")
    public ApiResponse<Map<String, Object>> cacheInvalidationLogs(
            @RequestParam(value = "page", required = false, defaultValue = "1") int page,
            @RequestParam(value = "pageSize", required = false, defaultValue = "20") int pageSize,
            @RequestParam(value = "namespace", required = false) String namespace,
            @RequestParam(value = "level", required = false) String level,
            @RequestParam(value = "eventType", required = false) String eventType,
            HttpServletRequest request) {
        String sql = "SELECT id, event_id, event_type, namespace, invalidation_level, affected_tables, "
                + "affected_dates, model_refs, tags, evicted_count, forced_epoch, reason, created_at "
                + "FROM jx_acl_cache_invalidation_log ORDER BY id DESC";
        List<CacheLogView> rows;
        try {
            rows = aclJdbc.query(sql, (rs, rowNum) -> new CacheLogView(
                    rs.getObject("id") == null ? null : ((Number) rs.getObject("id")).longValue(),
                    rs.getString("event_id"),
                    rs.getString("event_type"),
                    rs.getString("namespace"),
                    rs.getString("invalidation_level"),
                    rs.getString("affected_tables"),
                    rs.getString("affected_dates"),
                    rs.getString("model_refs"),
                    rs.getString("tags"),
                    rs.getObject("evicted_count") == null
                            ? 0L : ((Number) rs.getObject("evicted_count")).longValue(),
                    rs.getObject("forced_epoch") == null
                            ? null : ((Number) rs.getObject("forced_epoch")).longValue(),
                    rs.getString("reason"),
                    formatTimestamp(rs.getTimestamp("created_at"))));
        } catch (DataAccessException ex) {
            rows = List.of();
        }
        List<CacheLogView> filtered = rows.stream()
                .filter(r -> namespace == null || namespace.isBlank() || namespace.equals(r.namespace()))
                .filter(r -> level == null || level.isBlank()
                        || level.equalsIgnoreCase(r.invalidationLevel()))
                .filter(r -> eventType == null || eventType.isBlank() || eventType.equals(r.eventType()))
                .toList();
        int safePage = Math.max(1, page);
        int safeSize = normalizePageSize(pageSize);
        int total = filtered.size();
        int from = Math.min((safePage - 1) * safeSize, total);
        int to = Math.min(from + safeSize, total);
        return ApiResponse.ok(pageBody(filtered.subList(from, to), total, safePage, safeSize),
                traceId(request), request.getRequestURI());
    }

    @PostMapping("/cache/evict")
    public ApiResponse<Map<String, Object>> evictCache(
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request) {
        Map<String, Object> payload = body == null ? Map.of() : body;
        String namespace = text(payload, "namespace");
        if (namespace == null || namespace.isBlank()) {
            namespace = "default";
        }
        CacheInvalidationService.InvalidationRecord record =
                cacheInvalidationService.evictNamespace(namespace, "MANUAL_EVICT");
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("namespace", record.namespace());
        result.put("evicted", record.evictedCount());
        result.put("level", record.level());
        result.put("reason", record.reason());
        result.put("occurredAt", record.occurredAt().toString());
        return ApiResponse.ok(result, traceId(request), request.getRequestURI());
    }

    // ------------------------------------------------------------------ helpers

    private Map<String, Object> pluginView(PluginDescriptor descriptor) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("pluginId", descriptor.pluginId());
        view.put("pluginName", descriptor.pluginName());
        view.put("pluginVersion", descriptor.pluginVersion());
        view.put("spiVersion", descriptor.spiVersion());
        view.put("pluginKind", descriptor.pluginKind());
        view.put("sourceType", descriptor.sourceType());
        view.put("artifactLocation", descriptor.artifactLocation());
        view.put("provider", descriptor.provider());
        view.put("entryPoint", descriptor.entryPoint());
        view.put("priority", descriptor.priority());
        view.put("requires", descriptor.requires());
        view.put("capabilities", descriptor.capabilities());
        view.put("enabled", descriptor.enabled());
        return view;
    }

    private ExecutionContext buildContext(Map<String, Object> payload, String taskId) {
        String bizDateText = text(payload, "bizDate");
        LocalDate bizDate;
        try {
            bizDate = bizDateText == null ? LocalDate.now(SHANGHAI) : LocalDate.parse(bizDateText);
        } catch (RuntimeException ex) {
            bizDate = LocalDate.now(SHANGHAI);
        }
        String tenantId = text(payload, "tenantId");
        return ExecutionContext.builder()
                .executionId(UUID.randomUUID().toString())
                .traceId(taskId)
                .tenantId(tenantId == null || tenantId.isBlank() ? "default" : tenantId)
                .bizDate(bizDate)
                .batchNo(text(payload, "batchNo"))
                .operatorId(text(payload, "operatorId", "userId"))
                .params(asMap(payload, "params"))
                .sqlParams(asMap(payload, "sqlParams"))
                .maxRows(longValue(payload, "maxRows", 10_000L))
                .queryTimeoutMs(longValue(payload, "queryTimeoutMs", 30_000L))
                .forced(Boolean.TRUE.equals(payload.get("forced")))
                .build();
    }

    private static Map<String, Object> pageBody(List<?> records, int total, int page, int pageSize) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("records", records);
        body.put("items", records);
        body.put("list", records);
        body.put("total", total);
        body.put("page", page);
        body.put("pageSize", pageSize);
        body.put("totalPages", total == 0 ? 0 : (int) Math.ceil((double) total / pageSize));
        return body;
    }

    private static int normalizePageSize(int pageSize) {
        if (pageSize <= 0) {
            return DEFAULT_PAGE_SIZE;
        }
        return Math.min(pageSize, MAX_PAGE_SIZE);
    }

    private static String formatTimestamp(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toLocalDateTime().format(TS_FORMAT);
    }

    private static Long nullableLong(Object value) {
        if (value == null) {
            return null;
        }
        return value instanceof Number number ? number.longValue() : Long.valueOf(value.toString());
    }

    private static String text(Map<String, Object> payload, String... keys) {
        for (String key : keys) {
            Object value = payload.get(key);
            if (value != null) {
                String text = String.valueOf(value);
                if (!text.isBlank() && !"null".equalsIgnoreCase(text)) {
                    return text;
                }
            }
        }
        return null;
    }

    private static int intValue(Map<String, Object> payload, String key, int defaultValue) {
        Object value = payload.get(key);
        if (value instanceof Number number) {
            return number.intValue();
        }
        if (value != null) {
            try {
                return Integer.parseInt(String.valueOf(value).trim());
            } catch (NumberFormatException ignored) {
                return defaultValue;
            }
        }
        return defaultValue;
    }

    private static long longValue(Map<String, Object> payload, String key, long defaultValue) {
        Object value = payload.get(key);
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

    @SuppressWarnings("unchecked")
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

    private static String traceId(HttpServletRequest request) {
        String header = request.getHeader("X-Trace-Id");
        return header == null || header.isBlank()
                ? UUID.randomUUID().toString().replace("-", "") : header;
    }

    public record DatasourceView(
            String id,
            String dataSourceId,
            String name,
            String type,
            String jdbcUrl,
            String username,
            int maxConnections,
            int minConnections,
            boolean readOnly,
            boolean hasPassword) {
    }

    public record EtlLogView(
            String logId,
            String source,
            String taskId,
            String name,
            String taskType,
            String status,
            Integer progressPercent,
            String startedAt,
            String endedAt,
            Long successCount,
            Long failedCount,
            String errorCode,
            String message,
            String instanceId) {
    }

    public record CacheLogView(
            Long id,
            String eventId,
            String eventType,
            String namespace,
            String invalidationLevel,
            String affectedTables,
            String affectedDates,
            String modelRefs,
            String tags,
            long evictedCount,
            Long forcedEpoch,
            String reason,
            String createdAt) {
    }
}
