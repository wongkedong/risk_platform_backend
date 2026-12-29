package com.jxrisk.app.platform.preference;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jxrisk.app.platform.auth.CurrentUserContext;
import com.jxrisk.ext.api.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Per-user preference endpoints. The user ID always comes from {@link CurrentUserContext},
 * never from request parameters or bodies, preventing cross-user preference access.
 */
@RestController
@RequestMapping("/api/v1/platform/preferences")
public class PreferenceController {

    private final PreferenceRepository repository;
    private final ObjectMapper objectMapper;

    public PreferenceController(PreferenceRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    @GetMapping("/table-sort/{tableId}")
    public ApiResponse<TableSortView> getTableSort(@PathVariable("tableId") String tableId,
                                                    HttpServletRequest request) {
        String userId = CurrentUserContext.currentUserId();
        String raw = repository.findTableSort(userId, tableId).orElse(null);
        return ApiResponse.ok(new TableSortView(userId, tableId, parseJson(raw), raw, raw != null),
                traceId(request), request.getRequestURI());
    }

    @PutMapping("/table-sort/{tableId}")
    public ApiResponse<TableSortView> saveTableSort(@PathVariable("tableId") String tableId,
                                                    @RequestBody(required = false) JsonNode body,
                                                    HttpServletRequest request) {
        String userId = CurrentUserContext.currentUserId();
        JsonNode value = body;
        if (body != null && body.isObject() && body.has("columns")) {
            value = body.get("columns");
        }
        String raw = serialize(value);
        repository.saveTableSort(userId, tableId, raw);
        return ApiResponse.ok(new TableSortView(userId, tableId, parseJson(raw), raw, raw != null),
                traceId(request), request.getRequestURI());
    }

    @GetMapping("/search-condition/{formId}")
    public ApiResponse<SearchConditionView> getSearchCondition(@PathVariable("formId") String formId,
                                                               HttpServletRequest request) {
        String userId = CurrentUserContext.currentUserId();
        String raw = repository.findSearchCondition(userId, formId).orElse(null);
        return ApiResponse.ok(new SearchConditionView(userId, formId, parseJson(raw), raw, raw != null),
                traceId(request), request.getRequestURI());
    }

    @PutMapping("/search-condition/{formId}")
    public ApiResponse<SearchConditionView> saveSearchCondition(
            @PathVariable("formId") String formId,
            @RequestBody(required = false) JsonNode body,
            HttpServletRequest request) {
        String userId = CurrentUserContext.currentUserId();
        JsonNode value = body;
        if (body != null && body.isObject() && body.has("condition")) {
            value = body.get("condition");
        }
        String raw = serialize(value);
        repository.saveSearchCondition(userId, formId, raw);
        return ApiResponse.ok(new SearchConditionView(userId, formId, parseJson(raw), raw, raw != null),
                traceId(request), request.getRequestURI());
    }

    private String serialize(JsonNode node) {
        if (node == null || node.isNull()) {
            return null;
        }
        if (node.isTextual()) {
            return node.asText();
        }
        try {
            return objectMapper.writeValueAsString(node);
        } catch (Exception ex) {
            return node.toString();
        }
    }

    private Object parseJson(String raw) {
        if (raw == null) {
            return null;
        }
        try {
            return objectMapper.readTree(raw);
        } catch (Exception ex) {
            return raw;
        }
    }

    private static String traceId(HttpServletRequest request) {
        String header = request.getHeader("X-Trace-Id");
        return header == null || header.isBlank()
                ? UUID.randomUUID().toString().replace("-", "") : header;
    }

    public record TableSortView(String userId, String tableId, Object columns,
                                String columnsRaw, boolean configured) {
    }

    public record SearchConditionView(String userId, String formId, Object condition,
                                      String raw, boolean configured) {
    }
}
