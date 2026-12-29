package com.jxrisk.app.platform.dict;

import com.fasterxml.jackson.databind.JsonNode;
import com.jxrisk.ext.api.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Unified dictionary endpoints (single and batch).
 */
@RestController
@RequestMapping("/api/v1/platform/dicts")
public class DictController {

    private final UnifiedDictService dictService;

    public DictController(UnifiedDictService dictService) {
        this.dictService = dictService;
    }

    @GetMapping("/{source}/{code}")
    public ApiResponse<List<UnifiedDictRepository.DictItem>> getDict(
            @PathVariable("source") String source,
            @PathVariable("code") String code,
            HttpServletRequest request) {
        return ApiResponse.ok(dictService.getDict(source, code), traceId(request), request.getRequestURI());
    }

    @PostMapping("/batch")
    public ApiResponse<List<UnifiedDictService.BatchDictResult>> batch(
            @RequestBody(required = false) JsonNode body,
            HttpServletRequest request) {
        List<UnifiedDictService.DictQuery> queries = parseQueries(body);
        return ApiResponse.ok(dictService.getBatch(queries), traceId(request), request.getRequestURI());
    }

    private static List<UnifiedDictService.DictQuery> parseQueries(JsonNode body) {
        List<UnifiedDictService.DictQuery> queries = new ArrayList<>();
        if (body == null || body.isNull()) {
            return queries;
        }
        if (body.isArray()) {
            for (JsonNode node : body) {
                addNodeQuery(queries, node);
            }
            return queries;
        }
        if (!body.isObject()) {
            return queries;
        }
        for (String arrayField : List.of("items", "requests", "queries")) {
            JsonNode array = body.get(arrayField);
            if (array != null && array.isArray()) {
                for (JsonNode node : array) {
                    addNodeQuery(queries, node);
                }
                return queries;
            }
        }
        JsonNode sourceNode = body.get("source");
        JsonNode codeNode = body.get("code");
        if (sourceNode != null && sourceNode.isTextual()) {
            if (codeNode != null && codeNode.isTextual()) {
                queries.add(new UnifiedDictService.DictQuery(sourceNode.asText(), codeNode.asText()));
            }
            JsonNode codes = body.get("codes");
            if (codes != null && codes.isArray()) {
                for (JsonNode code : codes) {
                    queries.add(new UnifiedDictService.DictQuery(sourceNode.asText(), code.asText()));
                }
            }
            return queries;
        }
        // Map form: {"upms": ["CODE1", "CODE2"], "sys": ["CODE3"]}
        Iterator<Map.Entry<String, JsonNode>> fields = body.fields();
        while (fields.hasNext()) {
            Map.Entry<String, JsonNode> entry = fields.next();
            JsonNode value = entry.getValue();
            if (value == null || value.isNull()) {
                continue;
            }
            if (value.isArray()) {
                for (JsonNode code : value) {
                    queries.add(new UnifiedDictService.DictQuery(entry.getKey(), code.asText()));
                }
            } else if (value.isTextual()) {
                queries.add(new UnifiedDictService.DictQuery(entry.getKey(), value.asText()));
            }
        }
        return queries;
    }

    private static void addNodeQuery(List<UnifiedDictService.DictQuery> queries, JsonNode node) {
        if (node == null || !node.isObject()) {
            return;
        }
        JsonNode source = node.get("source");
        JsonNode code = node.get("code");
        if (source != null && source.isTextual() && code != null && code.isTextual()) {
            queries.add(new UnifiedDictService.DictQuery(source.asText(), code.asText()));
        }
    }

    private static String traceId(HttpServletRequest request) {
        String header = request.getHeader("X-Trace-Id");
        return header == null || header.isBlank()
                ? UUID.randomUUID().toString().replace("-", "") : header;
    }
}
