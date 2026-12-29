package com.jxrisk.app.acl.fin;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jxrisk.app.acl.log.SensitiveLogSanitizer;
import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.ext.api.ErrorCode;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Normalizes fin legacy responses ({@code PyResultData}):
 * success is determined by {@code status == true} and/or {@code code == "0"};
 * contradictory status/code pairs are rejected with 40005, upstream business failures
 * raise 40002 with a sanitized {@code msg_list} summary.
 */
@Component
public class FinProtocolNormalizer {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final int MSG_SUMMARY_MAX_LENGTH = 240;

    private final SensitiveLogSanitizer sanitizer;

    public FinProtocolNormalizer(SensitiveLogSanitizer sanitizer) {
        this.sanitizer = sanitizer;
    }

    public NormalizedFinResult normalize(String rawBody) {
        if (rawBody == null || rawBody.isBlank()) {
            throw new PlatformException(ErrorCode.FIN_RESULT_CONTRACT_MISMATCH, "上游响应为空");
        }
        JsonNode rootNode;
        try {
            rootNode = MAPPER.readTree(rawBody);
        } catch (Exception ex) {
            throw new PlatformException(ErrorCode.FIN_RESULT_CONTRACT_MISMATCH, "上游响应不是合法 JSON", ex);
        }
        if (rootNode == null || !rootNode.isObject()) {
            throw new PlatformException(ErrorCode.FIN_RESULT_CONTRACT_MISMATCH, "上游响应结构非法");
        }

        Boolean status = readStatus(rootNode.get("status"));
        String code = readText(rootNode.get("code"));
        String message = readText(rootNode.get("message"));
        boolean hasStatus = status != null;
        boolean hasCode = code != null && !code.isBlank();

        boolean success;
        if (hasStatus && hasCode && "0".equals(code)) {
            // status and code both present: they must agree except code "0" is the success code
            if (Boolean.FALSE.equals(status)) {
                throw new PlatformException(ErrorCode.FIN_RESULT_CONTRACT_MISMATCH,
                        "上游响应 status/code 语义矛盾");
            }
            success = true;
        } else if (hasStatus && hasCode) {
            boolean statusOk = Boolean.TRUE.equals(status);
            boolean codeOk = "0".equals(code);
            if (statusOk != codeOk) {
                throw new PlatformException(ErrorCode.FIN_RESULT_CONTRACT_MISMATCH,
                        "上游响应 status/code 语义矛盾");
            }
            success = statusOk && codeOk;
        } else if (hasStatus) {
            success = Boolean.TRUE.equals(status);
        } else if (hasCode) {
            success = "0".equals(code);
        } else {
            throw new PlatformException(ErrorCode.FIN_RESULT_CONTRACT_MISMATCH,
                    "上游响应缺少 status/code 判定字段");
        }

        List<Map<String, Object>> rootRows = readRows(rootNode.get("root"));
        List<Map<String, Object>> dataRows = readRows(rootNode.get("data"));
        List<Object> indNameList = readList(rootNode.get("ind_name_list"));
        List<Object> msgList = readList(rootNode.get("msg_list"));
        long total = readLong(rootNode.get("total"), rootRows.isEmpty() ? dataRows.size() : rootRows.size());
        int records = (int) readLong(rootNode.get("records"),
                Math.max(rootRows.size(), dataRows.size()));
        String dataCount = readText(rootNode.get("dataCount"));
        Map<String, Object> customerFields = readMap(rootNode.get("customer_fields"));
        Map<String, Object> groupTotal = readMap(rootNode.get("group_total"));

        if (!success) {
            String summary = summarizeMessages(msgList, message);
            throw new PlatformException(ErrorCode.FIN_EXECUTION_FAILED,
                    "上游算法执行失败: " + summary);
        }

        return new NormalizedFinResult(
                true, code, status, message, total, records,
                rootRows, dataRows, indNameList, msgList,
                summarizeMessages(msgList, message), customerFields, groupTotal, dataCount);
    }

    private Boolean readStatus(JsonNode node) {
        if (node == null || node.isNull()) {
            return null;
        }
        if (node.isBoolean()) {
            return node.asBoolean();
        }
        String text = node.asText();
        if (text == null || text.isBlank()) {
            return null;
        }
        String lower = text.trim().toLowerCase(Locale.ROOT);
        if ("true".equals(lower) || "1".equals(lower)) {
            return Boolean.TRUE;
        }
        if ("false".equals(lower) || "0".equals(lower)) {
            return Boolean.FALSE;
        }
        return null;
    }

    private static String readText(JsonNode node) {
        if (node == null || node.isNull()) {
            return null;
        }
        if (node.isTextual()) {
            return node.asText();
        }
        if (node.isNumber() || node.isBoolean()) {
            return node.asText();
        }
        return null;
    }

    private static long readLong(JsonNode node, long defaultValue) {
        if (node == null || node.isNull()) {
            return defaultValue;
        }
        if (node.isNumber()) {
            return node.asLong();
        }
        try {
            return Long.parseLong(node.asText().trim());
        } catch (Exception ex) {
            return defaultValue;
        }
    }

    private static List<Map<String, Object>> readRows(JsonNode node) {
        List<Map<String, Object>> rows = new ArrayList<>();
        if (node == null || node.isNull() || !node.isArray()) {
            return rows;
        }
        for (JsonNode item : node) {
            if (item != null && item.isObject()) {
                Map<String, Object> row = new LinkedHashMap<>();
                item.fields().forEachRemaining(entry -> row.put(entry.getKey(), convert(entry.getValue())));
                rows.add(row);
            }
        }
        return rows;
    }

    private static List<Object> readList(JsonNode node) {
        List<Object> values = new ArrayList<>();
        if (node == null || node.isNull() || !node.isArray()) {
            return values;
        }
        for (JsonNode item : node) {
            values.add(convert(item));
        }
        return values;
    }

    private static Map<String, Object> readMap(JsonNode node) {
        Map<String, Object> result = new LinkedHashMap<>();
        if (node == null || node.isNull() || !node.isObject()) {
            return result;
        }
        node.fields().forEachRemaining(entry -> result.put(entry.getKey(), convert(entry.getValue())));
        return result;
    }

    private static Object convert(JsonNode node) {
        if (node == null || node.isNull()) {
            return null;
        }
        if (node.isTextual()) {
            return node.asText();
        }
        if (node.isBoolean()) {
            return node.asBoolean();
        }
        if (node.isIntegralNumber()) {
            return node.asLong();
        }
        if (node.isFloatingPointNumber()) {
            return node.decimalValue();
        }
        if (node.isArray()) {
            List<Object> list = new ArrayList<>();
            for (JsonNode item : node) {
                list.add(convert(item));
            }
            return list;
        }
        if (node.isObject()) {
            Map<String, Object> map = new LinkedHashMap<>();
            node.fields().forEachRemaining(entry -> map.put(entry.getKey(), convert(entry.getValue())));
            return map;
        }
        return node.asText();
    }

    private String summarizeMessages(List<Object> msgList, String message) {
        List<String> parts = new ArrayList<>();
        for (Object item : msgList) {
            if (item instanceof Map<?, ?> map) {
                Object content = firstValue(map, "message_content", "messageContent", "message", "msg", "detail");
                if (content != null) {
                    parts.add(String.valueOf(content));
                }
            } else if (item != null) {
                parts.add(String.valueOf(item));
            }
        }
        if (parts.isEmpty() && message != null && !message.isBlank()) {
            parts.add(message);
        }
        String joined = String.join("; ", parts);
        String sanitized = sanitizer.sanitizeMessage(joined);
        if (sanitized == null) {
            return "";
        }
        return sanitized.length() > MSG_SUMMARY_MAX_LENGTH
                ? sanitized.substring(0, MSG_SUMMARY_MAX_LENGTH) : sanitized;
    }

    private static Object firstValue(Map<?, ?> map, String... keys) {
        for (String key : keys) {
            Object value = map.get(key);
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    public record NormalizedFinResult(
            boolean success,
            String code,
            Boolean status,
            String message,
            long total,
            int records,
            List<Map<String, Object>> root,
            List<Map<String, Object>> data,
            List<Object> indNameList,
            List<Object> msgList,
            String msgSummary,
            Map<String, Object> customerFields,
            Map<String, Object> groupTotal,
            String dataCount) {

        public NormalizedFinResult {
            root = root == null ? List.of() : List.copyOf(root);
            data = data == null ? List.of() : List.copyOf(data);
            indNameList = indNameList == null ? List.of() : List.copyOf(indNameList);
            msgList = msgList == null ? List.of() : List.copyOf(msgList);
            customerFields = customerFields == null ? Map.of() : Map.copyOf(customerFields);
            groupTotal = groupTotal == null ? Map.of() : Map.copyOf(groupTotal);
        }

        public Map<String, Object> toResponseMap() {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("code", code == null ? "0" : code);
            result.put("status", status == null ? Boolean.TRUE : status);
            result.put("message", message == null ? "" : message);
            result.put("total", total);
            result.put("records", records);
            result.put("root", root);
            result.put("data", data);
            result.put("ind_name_list", indNameList);
            result.put("msg_list", msgList);
            result.put("customer_fields", customerFields);
            result.put("group_total", groupTotal);
            result.put("dataCount", dataCount == null ? String.valueOf(records) : dataCount);
            return result;
        }

        public long rowCount() {
            return Math.max(root.size(), data.size());
        }
    }
}
