package com.jxrisk.app.acl.fin;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.ext.api.ErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Reads fin compatibility metadata from the real legacy tables:
 * {@code cjc_view} (VIEW_NAME/VIEW_PARAMS) and {@code tm_sys_parameter} (TICM-ZT cache switch).
 */
@Repository
public class FinMetadataRepository {

    private static final Logger log = LoggerFactory.getLogger(FinMetadataRepository.class);
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final TypeReference<LinkedHashMap<String, Object>> MAP_TYPE = new TypeReference<>() {
    };

    private final DataSource dataSource;

    public FinMetadataRepository(@Qualifier("aclDataSource") DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public ViewDefinition readView(String viewName) {
        if (viewName == null || viewName.isBlank()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "resource 不能为空");
        }
        String sql = "SELECT VIEW_NAME, VIEW_PARAMS FROM cjc_view WHERE VIEW_NAME = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, viewName);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new PlatformException(ErrorCode.INVALID_PARAMETER,
                            "API_1200 视图不存在: " + viewName);
                }
                String name = rs.getString("VIEW_NAME");
                String paramsJson = rs.getString("VIEW_PARAMS");
                return new ViewDefinition(name, paramsJson, parseConfig(paramsJson));
            }
        } catch (SQLException ex) {
            throw new PlatformException(ErrorCode.SYSTEM_ERROR, "读取 cjc_view 失败: " + ex.getMessage(), ex);
        }
    }

    /**
     * Reads {@code tm_sys_parameter(PARACODE='TICM-ZT')} cache switch. Missing table/row defaults to disabled.
     */
    public boolean isCtiCacheEnabled() {
        String sql = "SELECT PARAVALUE FROM tm_sys_parameter WHERE PARACODE = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, "TICM-ZT");
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return false;
                }
                return isTruthy(rs.getString("PARAVALUE"));
            }
        } catch (SQLException ex) {
            log.debug("tm_sys_parameter TICM-ZT lookup skipped: {}", ex.getMessage());
            return false;
        }
    }

    private Map<String, Object> parseConfig(String paramsJson) {
        if (paramsJson == null || paramsJson.isBlank()) {
            return Map.of();
        }
        try {
            LinkedHashMap<String, Object> parsed = MAPPER.readValue(paramsJson, MAP_TYPE);
            return parsed == null ? Map.of() : parsed;
        } catch (Exception ex) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "cjc_view.VIEW_PARAMS 不是合法 JSON");
        }
    }

    private static boolean isTruthy(String value) {
        if (value == null) {
            return false;
        }
        String lower = value.trim().toLowerCase(Locale.ROOT);
        return "true".equals(lower) || "1".equals(lower) || "y".equals(lower)
                || "on".equals(lower) || "open".equals(lower) || "enable".equals(lower);
    }

    public record ViewDefinition(String viewName, String paramsJson, Map<String, Object> config) {
        public ViewDefinition {
            config = config == null ? Map.of() : config;
        }
    }
}
