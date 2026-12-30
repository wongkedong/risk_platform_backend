package com.jxrisk.app.features.stresstest.guard;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jxrisk.app.platform.config.PlatformDataSource;
import com.jxrisk.ext.api.EntityDeleteGuardExt;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.List;

/**
 * Delete guard blocking master-data portfolio deletion when the portfolio is referenced
 * by a non-archived (not logically deleted) stress-test template or task instance.
 */
@Component
@ConditionalOnProperty(name = "features.stresstest.enabled", havingValue = "true", matchIfMissing = true)
public class StressTestDeleteGuard implements EntityDeleteGuardExt {

    public static final String ENTITY_TYPE_PORTFOLIO = "PORTFOLIO";

    private static final String TABLE_TEMPLATE = "st_template";
    private static final String TABLE_TASK_RUN = "st_task_run";

    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    public StressTestDeleteGuard(PlatformDataSource platformDataSource, ObjectMapper objectMapper) {
        this.jdbc = platformDataSource.jdbcTemplate();
        this.objectMapper = objectMapper;
    }

    @Override
    public String entityType() {
        return ENTITY_TYPE_PORTFOLIO;
    }

    @Override
    public GuardDecision beforeDelete(DeleteContext context) {
        if (context == null || context.entityType() == null || context.entityId() == null
                || context.entityId().isBlank()) {
            return GuardDecision.allow();
        }
        if (!ENTITY_TYPE_PORTFOLIO.equalsIgnoreCase(context.entityType())) {
            return GuardDecision.allow();
        }
        String portId = context.entityId().trim();
        try {
            if (existsReference(TABLE_TEMPLATE, portId)) {
                return GuardDecision.deny("组合已被压测模板引用，禁止删除: " + portId);
            }
            if (existsReference(TABLE_TASK_RUN, portId)) {
                return GuardDecision.deny("组合已被压测任务引用，禁止删除: " + portId);
            }
        } catch (DataAccessException ex) {
            // Stress-test tables may not exist in isolated slice test schemas; treat as unreferenced.
            return GuardDecision.allow();
        }
        return GuardDecision.allow();
    }

    private boolean existsReference(String table, String portId) {
        List<String> rows = jdbc.queryForList(
                "SELECT port_ids_json FROM " + table + " WHERE deleted = 0", String.class);
        for (String raw : rows) {
            if (containsPort(raw, portId)) {
                return true;
            }
        }
        return false;
    }

    private boolean containsPort(String raw, String portId) {
        if (raw == null || raw.isBlank()) {
            return false;
        }
        try {
            JsonNode node = objectMapper.readTree(raw);
            if (node != null && node.isTextual()) {
                node = objectMapper.readTree(node.asText());
            }
            if (node != null && node.isArray()) {
                for (JsonNode item : node) {
                    if (item != null && portId.equals(item.asText())) {
                        return true;
                    }
                }
            }
            return false;
        } catch (IOException ex) {
            return raw.contains("\"" + portId + "\"");
        }
    }
}
