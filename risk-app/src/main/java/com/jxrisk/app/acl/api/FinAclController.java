package com.jxrisk.app.acl.api;

import com.jxdatamid.spi.model.AsyncReceipt;
import com.jxrisk.app.acl.fin.FinAsyncStressAdapter;
import com.jxrisk.app.acl.fin.FinPyResultRequest;
import com.jxrisk.app.acl.fin.FinStressRequest;
import com.jxrisk.app.acl.fin.FinSyncQueryAdapter;
import com.jxrisk.ext.api.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * ACL fin outbound endpoints: online getPyResult (or heavy async export when export flags are set)
 * and async stress test submission.
 */
@RestController
@RequestMapping("/api/v1/acl/fin")
public class FinAclController {

    private final FinSyncQueryAdapter syncQueryAdapter;
    private final FinAsyncStressAdapter asyncAdapter;

    public FinAclController(FinSyncQueryAdapter syncQueryAdapter, FinAsyncStressAdapter asyncAdapter) {
        this.syncQueryAdapter = syncQueryAdapter;
        this.asyncAdapter = asyncAdapter;
    }

    @PostMapping("/getPyResult")
    public ApiResponse<Object> getPyResult(@RequestBody(required = false) Map<String, Object> body,
                                           HttpServletRequest request) {
        Map<String, Object> payload = body == null ? Map.of() : body;
        String operator = operator(request);
        FinPyResultRequest finRequest = toPyResultRequest(payload);
        Object data;
        if (syncQueryAdapter.isExportRequest(finRequest)) {
            data = asyncAdapter.submitExport(finRequest, operator);
        } else {
            data = syncQueryAdapter.getPyResult(finRequest, operator);
        }
        return ApiResponse.ok(data, traceId(request), request.getRequestURI());
    }

    @PostMapping("/export")
    public ApiResponse<AsyncReceipt> export(@RequestBody(required = false) Map<String, Object> body,
                                            HttpServletRequest request) {
        Map<String, Object> payload = body == null ? Map.of() : body;
        FinPyResultRequest finRequest = toPyResultRequest(payload);
        return ApiResponse.ok(asyncAdapter.submitExport(finRequest, operator(request)),
                traceId(request), request.getRequestURI());
    }

    @PostMapping("/stress-test")
    public ApiResponse<AsyncReceipt> stressTest(@RequestBody(required = false) Map<String, Object> body,
                                                HttpServletRequest request) {
        Map<String, Object> payload = body == null ? Map.of() : body;
        FinStressRequest stressRequest = toStressRequest(payload);
        return ApiResponse.ok(asyncAdapter.submitStress(stressRequest, operator(request)),
                traceId(request), request.getRequestURI());
    }

    private FinPyResultRequest toPyResultRequest(Map<String, Object> payload) {
        String resource = text(payload, "resource", "apiName", "viewName");
        Map<String, Object> paramMaps = asMap(payload, "paramMaps", "param_maps", "params");
        Map<String, Object> param = asMap(payload, "param");
        String apiCallType = text(payload, "apiCallType", "api_call_type");
        Integer startrow = intValue(payload, "startrow", "startRow");
        Integer rownum = intValue(payload, "rownum", "rowNum");
        String fileType = text(payload, "fileType", "file_type");
        String exportName = text(payload, "exportName", "export_name");
        Map<String, Object> rawFlags = new LinkedHashMap<>(payload);
        return new FinPyResultRequest(resource, paramMaps, param, apiCallType,
                startrow, rownum, rawFlags, fileType, exportName);
    }

    private FinStressRequest toStressRequest(Map<String, Object> payload) {
        String taskType = text(payload, "taskType", "task_type", "method");
        String baseDate = text(payload, "base_date", "baseDate");
        List<String> portIds = listValue(payload, "port_ids", "portIds");
        String sceneId = text(payload, "scene_id", "sceneId");
        String testName = text(payload, "test_name", "testName");
        String penetrateType = text(payload, "PENETRATE_TYPE", "penetrateType", "penetrate_type");
        String testId = text(payload, "test_id", "testId");
        String remark = text(payload, "remark");
        String sceneType = text(payload, "scene_type", "sceneType");
        String sceneProfitType = text(payload, "scene_profit_type", "sceneProfitType");
        String userId = text(payload, "user_id", "userId");
        String dept = text(payload, "dept");
        String tenantId = text(payload, "tenant_id", "tenantId");
        return new FinStressRequest(taskType, baseDate, portIds, sceneId, testName,
                penetrateType, testId, remark, sceneType, sceneProfitType, userId, dept, tenantId);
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

    private static List<String> listValue(Map<String, Object> payload, String... keys) {
        for (String key : keys) {
            Object value = payload.get(key);
            if (value == null) {
                continue;
            }
            List<String> result = new ArrayList<>();
            if (value instanceof List<?> list) {
                for (Object item : list) {
                    if (item != null && !String.valueOf(item).isBlank()) {
                        result.add(String.valueOf(item).trim());
                    }
                }
                return result;
            }
            for (String part : String.valueOf(value).split(",")) {
                if (!part.isBlank()) {
                    result.add(part.trim());
                }
            }
            return result;
        }
        return List.of();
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

    private static String operator(HttpServletRequest request) {
        String header = request.getHeader("X-Operator-Id");
        return header == null || header.isBlank() ? "system" : header.trim();
    }

    private static String traceId(HttpServletRequest request) {
        String header = request.getHeader("X-Trace-Id");
        return header == null || header.isBlank()
                ? UUID.randomUUID().toString().replace("-", "") : header;
    }
}
