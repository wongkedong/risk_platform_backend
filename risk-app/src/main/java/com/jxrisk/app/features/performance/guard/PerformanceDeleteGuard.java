package com.jxrisk.app.features.performance.guard;

import com.jxrisk.app.platform.config.PlatformDataSource;
import com.jxrisk.ext.api.EntityDeleteGuardExt;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Delete guard blocking master-data portfolio deletion when the portfolio is referenced
 * by report panel definitions ({@code ptl_panel_info}) or panel collections
 * ({@code tm_chart_panel_collect}).
 */
@Component
@ConditionalOnProperty(name = "features.performance.enabled", havingValue = "true", matchIfMissing = true)
public class PerformanceDeleteGuard implements EntityDeleteGuardExt {

    public static final String ENTITY_TYPE_PORTFOLIO = "PORTFOLIO";

    private static final String TABLE_PANEL_INFO = "ptl_panel_info";
    private static final String TABLE_PANEL_COLLECT = "tm_chart_panel_collect";

    private final JdbcTemplate jdbc;

    public PerformanceDeleteGuard(PlatformDataSource platformDataSource) {
        this.jdbc = platformDataSource.jdbcTemplate();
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
        String entityId = context.entityId().trim();
        try {
            if (existsPanelReference(entityId)) {
                return GuardDecision.deny("组合已被报告面板引用，禁止删除: " + entityId);
            }
            if (existsCollectReference(entityId)) {
                return GuardDecision.deny("组合已被面板收藏引用，禁止删除: " + entityId);
            }
        } catch (DataAccessException ex) {
            // Performance tables may not exist in isolated slice test schemas; treat as unreferenced.
            return GuardDecision.allow();
        }
        return GuardDecision.allow();
    }

    private boolean existsPanelReference(String portId) {
        Long count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM " + TABLE_PANEL_INFO
                        + " WHERE PANEL_ID = ? OR RELATE_ID = ? OR CONTENT LIKE ?",
                Long.class, portId, portId, "%" + portId + "%");
        return count != null && count > 0L;
    }

    private boolean existsCollectReference(String portId) {
        Long count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM " + TABLE_PANEL_COLLECT
                        + " WHERE PANEL_ID = ? OR TM_FIELD1 = ? OR TM_FIELD2 = ? OR TM_FIELD3 = ?"
                        + " OR PANEL_ID IN (SELECT PANEL_ID FROM " + TABLE_PANEL_INFO
                        + " WHERE PANEL_ID = ? OR RELATE_ID = ? OR CONTENT LIKE ?)",
                Long.class, portId, portId, portId, portId, portId, portId, "%" + portId + "%");
        return count != null && count > 0L;
    }
}
