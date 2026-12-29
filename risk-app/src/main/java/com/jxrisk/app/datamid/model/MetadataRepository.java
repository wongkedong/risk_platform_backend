package com.jxrisk.app.datamid.model;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jxrisk.app.datamid.datasource.DbTypeMapper;
import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.ext.api.ErrorCode;
import com.jxdatamid.spi.dialect.DataSourceConfig;
import com.jxdatamid.spi.dialect.DataSourceType;
import com.zaxxer.hikari.HikariDataSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Read-only reader of the existing MySQL metadata tables
 * ({@code jxd_datamodel_*} and {@code cjc_class_index_map}).
 */
@Repository
public class MetadataRepository {

    private static final String SELECT_DATASOURCE =
            "SELECT SEQ_NO, DATA_SOURCE_NAME, DB_TYPE, DB_URL, DATA_BASE, DB_USER, DB_PASS_CODE, MAXCONNE, MAXSHARE, MINCACHE "
                    + "FROM jxd_datamodel_datasource";

    private final DataSource metadataDataSource;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired
    public MetadataRepository(Environment environment) {
        this(createLazyMetadataDataSource(environment));
    }

    public MetadataRepository(DataSource metadataDataSource) {
        this.metadataDataSource = metadataDataSource;
    }

    private static DataSource createLazyMetadataDataSource(Environment environment) {
        HikariDataSource ds = new HikariDataSource();
        ds.setJdbcUrl(environment.getProperty("jxdatamid.metadata.jdbc-url",
                "jdbc:mysql://127.0.0.1:3306/cebrisk?useUnicode=true&characterEncoding=UTF-8&useSSL=false&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true"));
        ds.setUsername(environment.getProperty("jxdatamid.metadata.username", ""));
        ds.setPassword(environment.getProperty("jxdatamid.metadata.password", ""));
        int maxPool = environment.getProperty("jxdatamid.metadata.max-pool-size", Integer.class, 8);
        ds.setMaximumPoolSize(Math.max(1, maxPool));
        ds.setMinimumIdle(0);
        ds.setPoolName("jx-metadata-pool");
        ds.setConnectionTimeout(environment.getProperty("jxdatamid.metadata.connection-timeout-ms", Long.class, 5_000L));
        return ds;
    }

    public Optional<DataSourceConfig> findDataSource(String dataSourceId) {
        if (dataSourceId == null || dataSourceId.isBlank()) {
            return Optional.empty();
        }
        try (Connection conn = metadataDataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SELECT_DATASOURCE + " WHERE SEQ_NO = ?")) {
            ps.setString(1, dataSourceId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapDataSourceRow(rs));
                }
                return Optional.empty();
            }
        } catch (SQLException ex) {
            throw new PlatformException(ErrorCode.SYSTEM_ERROR, "读取数据源配置失败: " + ex.getMessage(), ex);
        }
    }

    public List<DataSourceConfig> listDataSources() {
        List<DataSourceConfig> list = new ArrayList<>();
        try (Connection conn = metadataDataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SELECT_DATASOURCE)) {
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapDataSourceRow(rs));
                }
            }
        } catch (SQLException ex) {
            throw new PlatformException(ErrorCode.SYSTEM_ERROR, "读取数据源列表失败: " + ex.getMessage(), ex);
        }
        return List.copyOf(list);
    }

    public List<String> listSingleModelCodes() {
        List<String> codes = new ArrayList<>();
        try (Connection conn = metadataDataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT MODEL_CODE FROM jxd_datamodel_single ORDER BY MODEL_CODE");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String code = rs.getString("MODEL_CODE");
                if (code != null && !code.isBlank()) {
                    codes.add(code);
                }
            }
        } catch (SQLException ex) {
            throw new PlatformException(ErrorCode.SYSTEM_ERROR, "读取单元模型列表失败: " + ex.getMessage(), ex);
        }
        return List.copyOf(codes);
    }

    public List<ModelSummary> listSingleModelSummaries() {
        String sql = "SELECT MODEL_CODE, MODEL_NAME, MODEL_DESC, MODEL_TYPE, READ_DB_TYPE, WRITE_DB_TYPE "
                + "FROM jxd_datamodel_single ORDER BY MODEL_CODE";
        List<ModelSummary> result = new ArrayList<>();
        try (Connection conn = metadataDataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.add(new ModelSummary(
                        rs.getString("MODEL_CODE"),
                        rs.getString("MODEL_NAME"),
                        rs.getString("MODEL_DESC"),
                        "SINGLE",
                        rs.getString("MODEL_TYPE"),
                        rs.getString("READ_DB_TYPE"),
                        rs.getString("WRITE_DB_TYPE"),
                        null));
            }
        } catch (SQLException ex) {
            throw new PlatformException(ErrorCode.SYSTEM_ERROR, "读取单元模型列表失败: " + ex.getMessage(), ex);
        }
        return List.copyOf(result);
    }

    public List<ModelSummary> listCompositeModelSummaries() {
        String sql = "SELECT MODEL_CODE, MODEL_NAME, MODEL_DESC, IND_LEVEL FROM jxd_datamodel_dubbo "
                + "ORDER BY MODEL_CODE";
        List<ModelSummary> result = new ArrayList<>();
        try (Connection conn = metadataDataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.add(new ModelSummary(
                        rs.getString("MODEL_CODE"),
                        rs.getString("MODEL_NAME"),
                        rs.getString("MODEL_DESC"),
                        "COMPOSITE",
                        null,
                        null,
                        null,
                        rs.getString("IND_LEVEL")));
            }
        } catch (SQLException ex) {
            throw new PlatformException(ErrorCode.SYSTEM_ERROR, "读取复合模型列表失败: " + ex.getMessage(), ex);
        }
        return List.copyOf(result);
    }

    public Optional<SingleModelMeta> findSingleModel(String modelCode) {
        if (modelCode == null || modelCode.isBlank()) {
            return Optional.empty();
        }
        SingleModelMeta base = querySingleModel(modelCode);
        if (base == null) {
            return Optional.empty();
        }
        List<FieldMeta> fields = queryFields(modelCode);
        List<ParamMeta> params = querySingleParams(modelCode);
        ReadInfo readInfo = queryReadInfo(modelCode);
        return Optional.of(new SingleModelMeta(
                base.modelCode(), base.classInfoId(), base.modelName(), base.modelDesc(), base.modelType(),
                base.readDbType(), base.writeDbType(), base.appendCriteria(), readInfo, fields, params));
    }

    public Optional<CompositeModelMeta> findCompositeModel(String modelCode) {
        if (modelCode == null || modelCode.isBlank()) {
            return Optional.empty();
        }
        CompositeModelMeta base = queryCompositeBase(modelCode);
        if (base == null) {
            return Optional.empty();
        }
        List<CompositeFieldMeta> fields = queryCompositeFields(modelCode);
        List<DubParamMeta> params = queryDubParams(modelCode);
        List<JoinEdge> joins = queryJoinEdges(base.classInfoId());
        return Optional.of(new CompositeModelMeta(
                base.modelCode(), base.classInfoId(), base.modelName(), base.modelDesc(), base.indLevel(),
                fields, params, joins));
    }

    private SingleModelMeta querySingleModel(String modelCode) {
        String sql = "SELECT MODEL_CODE, CLASS_INFO_ID, MODEL_NAME, MODEL_DESC, MODEL_TYPE, READ_DB_TYPE, WRITE_DB_TYPE, IS_APPEND "
                + "FROM jxd_datamodel_single WHERE MODEL_CODE = ?";
        try (Connection conn = metadataDataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, modelCode);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                return new SingleModelMeta(
                        rs.getString("MODEL_CODE"),
                        rs.getString("CLASS_INFO_ID"),
                        rs.getString("MODEL_NAME"),
                        rs.getString("MODEL_DESC"),
                        rs.getString("MODEL_TYPE"),
                        rs.getString("READ_DB_TYPE"),
                        rs.getString("WRITE_DB_TYPE"),
                        rs.getInt("IS_APPEND") != 0,
                        null, List.of(), List.of());
            }
        } catch (SQLException ex) {
            throw new PlatformException(ErrorCode.SYSTEM_ERROR, "读取单元模型元数据失败: " + ex.getMessage(), ex);
        }
    }

    private ReadInfo queryReadInfo(String modelCode) {
        String sql = "SELECT READINFO_ID, DATASOURCE_ID, DBTYPE, `SQL` FROM jxd_datamodel_readinfo WHERE MODEL_CODE = ?";
        try (Connection conn = metadataDataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, modelCode);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                return new ReadInfo(
                        rs.getString("READINFO_ID"),
                        rs.getString("DATASOURCE_ID"),
                        rs.getString("DBTYPE"),
                        rs.getString("SQL"));
            }
        } catch (SQLException ex) {
            throw new PlatformException(ErrorCode.SYSTEM_ERROR, "读取模型 SQL 失败: " + ex.getMessage(), ex);
        }
    }

    private List<FieldMeta> queryFields(String modelCode) {
        String sql = "SELECT FIELD_KEY, FIELD_ALIAS, FIELD_LABEL, FIELD_TYPE, FIELD_DESC, FIELD_HIDE, BACK_FUNC "
                + "FROM jxd_datamodel_field WHERE model_code = ?";
        List<FieldMeta> result = new ArrayList<>();
        try (Connection conn = metadataDataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, modelCode);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(new FieldMeta(
                            rs.getString("FIELD_KEY"),
                            rs.getString("FIELD_ALIAS"),
                            rs.getString("FIELD_LABEL"),
                            rs.getString("FIELD_TYPE"),
                            rs.getString("FIELD_DESC"),
                            rs.getBoolean("FIELD_HIDE"),
                            rs.getString("BACK_FUNC")));
                }
            }
        } catch (SQLException ex) {
            throw new PlatformException(ErrorCode.SYSTEM_ERROR, "读取模型字段元数据失败: " + ex.getMessage(), ex);
        }
        return List.copyOf(result);
    }

    private List<ParamMeta> querySingleParams(String modelCode) {
        String sql = "SELECT PARAM, PARAM_DESC, PARAM_TYPE, CRITERIA_LEFT, CALC_METHOD, DEFAULT_VALUE, must_not_empty "
                + "FROM jxd_singlemodel_params WHERE model_code = ?";
        List<ParamMeta> result = new ArrayList<>();
        try (Connection conn = metadataDataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, modelCode);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(new ParamMeta(
                            rs.getString("PARAM"),
                            rs.getString("PARAM_DESC"),
                            rs.getString("PARAM_TYPE"),
                            rs.getString("CRITERIA_LEFT"),
                            rs.getString("CALC_METHOD"),
                            rs.getString("DEFAULT_VALUE"),
                            rs.getBoolean("must_not_empty")));
                }
            }
        } catch (SQLException ex) {
            throw new PlatformException(ErrorCode.SYSTEM_ERROR, "读取模型参数元数据失败: " + ex.getMessage(), ex);
        }
        return List.copyOf(result);
    }

    private CompositeModelMeta queryCompositeBase(String modelCode) {
        String sql = "SELECT MODEL_CODE, CLASS_INFO_ID, MODEL_NAME, MODEL_DESC, IND_LEVEL FROM jxd_datamodel_dubbo WHERE MODEL_CODE = ?";
        try (Connection conn = metadataDataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, modelCode);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                return new CompositeModelMeta(
                        rs.getString("MODEL_CODE"),
                        rs.getString("CLASS_INFO_ID"),
                        rs.getString("MODEL_NAME"),
                        rs.getString("MODEL_DESC"),
                        rs.getString("IND_LEVEL"),
                        List.of(), List.of(), List.of());
            }
        } catch (SQLException ex) {
            throw new PlatformException(ErrorCode.SYSTEM_ERROR, "读取复合模型元数据失败: " + ex.getMessage(), ex);
        }
    }

    private List<CompositeFieldMeta> queryCompositeFields(String modelCode) {
        String sql = "SELECT SINGLE_MODEL_CODE, FIELD_KEY, FIELD_ALIAS, FIELD_LABEL, FIELD_TYPE, FIELD_DESC, field_hide "
                + "FROM jxd_dmdubbo_field WHERE MODEL_CODE = ? ORDER BY SEQ_NO";
        List<CompositeFieldMeta> result = new ArrayList<>();
        try (Connection conn = metadataDataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, modelCode);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(new CompositeFieldMeta(
                            rs.getString("FIELD_KEY"),
                            rs.getString("FIELD_ALIAS"),
                            rs.getString("FIELD_LABEL"),
                            rs.getString("FIELD_TYPE"),
                            rs.getString("FIELD_DESC"),
                            rs.getBoolean("field_hide"),
                            rs.getString("SINGLE_MODEL_CODE")));
                }
            }
        } catch (SQLException ex) {
            throw new PlatformException(ErrorCode.SYSTEM_ERROR, "读取复合模型字段失败: " + ex.getMessage(), ex);
        }
        return List.copyOf(result);
    }

    private List<DubParamMeta> queryDubParams(String modelCode) {
        String sql = "SELECT PARAM_NAME, PARAM_TYPE, PARAM_DESC, CALC_METHOD, FIELD_NAME FROM jxd_dubmodel_params WHERE MODEL_CODE = ? ORDER BY SEQ_NO";
        List<DubParamMeta> result = new ArrayList<>();
        try (Connection conn = metadataDataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, modelCode);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(new DubParamMeta(
                            rs.getString("PARAM_NAME"),
                            rs.getString("PARAM_TYPE"),
                            rs.getString("PARAM_DESC"),
                            rs.getString("CALC_METHOD"),
                            rs.getString("FIELD_NAME")));
                }
            }
        } catch (SQLException ex) {
            throw new PlatformException(ErrorCode.SYSTEM_ERROR, "读取复合模型参数失败: " + ex.getMessage(), ex);
        }
        return List.copyOf(result);
    }

    private List<JoinEdge> queryJoinEdges(String classInfoId) {
        if (classInfoId == null || classInfoId.isBlank()) {
            return List.of();
        }
        String sql = "SELECT CLASS_INFO_ID, INDEX_TEXT FROM cjc_class_index_map WHERE CLASS_INFO_ID = ?";
        try (Connection conn = metadataDataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, classInfoId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return List.of();
                }
                return parseJoinEdges(rs.getString("INDEX_TEXT"));
            }
        } catch (SQLException ex) {
            throw new PlatformException(ErrorCode.SYSTEM_ERROR, "读取复合模型关联关系失败: " + ex.getMessage(), ex);
        }
    }

    List<JoinEdge> parseJoinEdges(String indexText) {
        if (indexText == null || indexText.isBlank()) {
            return List.of();
        }
        try {
            JsonNode root = objectMapper.readTree(indexText);
            List<JoinEdge> edges = new ArrayList<>();
            if (root != null && root.isArray()) {
                for (JsonNode node : root) {
                    String indexInfo = text(node, "indexInfo");
                    String indexInfo2 = text(node, "indexInfo2");
                    List<String> keys1 = stringList(node.get("appJoinKey"));
                    List<String> keys2 = stringList(node.get("appJoinKey2"));
                    String joinType = text(node, "joinType");
                    if (indexInfo != null || indexInfo2 != null) {
                        edges.add(new JoinEdge(indexInfo, indexInfo2, keys1, keys2, joinType));
                    }
                }
            }
            return List.copyOf(edges);
        } catch (Exception ex) {
            // malformed legacy metadata must not fail reading unrelated models; join validation handles absence
            return List.of();
        }
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() ? null : value.asText();
    }

    private static List<String> stringList(JsonNode node) {
        if (node == null || node.isNull()) {
            return List.of();
        }
        Set<String> values = new LinkedHashSet<>();
        if (node.isArray()) {
            for (JsonNode item : node) {
                if (item != null && !item.isNull()) {
                    String text = item.asText();
                    if (!text.isBlank()) {
                        values.add(text.trim());
                    }
                }
            }
        } else {
            String raw = node.asText();
            if (raw != null) {
                for (String part : raw.split(",")) {
                    if (!part.isBlank()) {
                        values.add(part.trim());
                    }
                }
            }
        }
        return List.copyOf(values);
    }

    private DataSourceConfig mapDataSourceRow(ResultSet rs) throws SQLException {
        String id = rs.getString("SEQ_NO");
        String name = rs.getString("DATA_SOURCE_NAME");
        String rawType = rs.getString("DB_TYPE");
        String rawUrl = rs.getString("DB_URL");
        String database = rs.getString("DATA_BASE");
        String user = rs.getString("DB_USER");
        String secret = rs.getString("DB_PASS_CODE");
        int maxConnections = rs.getInt("MAXCONNE");
        int minCached = rs.getInt("MINCACHE");
        DataSourceType type = DbTypeMapper.fromLegacy(rawType);
        String jdbcUrl = normalizeJdbcUrl(type, rawUrl, database);
        return new DataSourceConfig(
                id,
                name == null || name.isBlank() ? id : name,
                type,
                jdbcUrl,
                user,
                secret,
                maxConnections <= 0 ? 8 : maxConnections,
                Math.max(minCached, 0),
                false,
                5_000L,
                Map.of());
    }

    public static String normalizeJdbcUrl(DataSourceType type, String rawUrl, String database) {
        if (rawUrl == null || rawUrl.isBlank()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "数据源地址为空");
        }
        String url = rawUrl.trim();
        if (url.startsWith("jdbc:")) {
            return url;
        }
        String prefix;
        if (type == DataSourceType.MYSQL) {
            prefix = "jdbc:mysql://";
        } else if (type == DataSourceType.CLICKHOUSE) {
            prefix = "jdbc:clickhouse://";
        } else if (type == DataSourceType.POSTGRESQL) {
            prefix = "jdbc:postgresql://";
        } else {
            prefix = "jdbc:" + type.name().toLowerCase(java.util.Locale.ROOT) + "://";
        }
        String hostAndDb = url;
        boolean hasPath = hasDatabasePath(url);
        if (!hasPath && database != null && !database.isBlank()) {
            hostAndDb = url + "/" + database;
        }
        String normalized = prefix + hostAndDb;
        if (type == DataSourceType.MYSQL && !normalized.contains("?")) {
            normalized = normalized + "?useUnicode=true&characterEncoding=UTF-8&useSSL=false&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true";
        }
        return normalized;
    }

    private static boolean hasDatabasePath(String url) {
        int schemeEnd = url.indexOf("://");
        int searchFrom = schemeEnd >= 0 ? schemeEnd + 3 : 0;
        int slash = url.indexOf('/', searchFrom);
        int question = url.indexOf('?', searchFrom);
        return slash >= 0 && (question < 0 || slash < question);
    }

    public record ModelSummary(String modelCode, String modelName, String modelDesc,
                               String modelKind, String modelType, String readDbType,
                               String writeDbType, String indLevel) {
    }

    public record ReadInfo(String readInfoId, String dataSourceId, String dbType, String sql) {
    }

    public record FieldMeta(String key, String alias, String label, String type, String desc,
                            boolean hide, String backFunc) {
    }

    public record ParamMeta(String param, String desc, String paramType, String criteriaLeft,
                            String calcMethod, String defaultValue, boolean mustNotEmpty) {
    }

    public record SingleModelMeta(
            String modelCode,
            String classInfoId,
            String modelName,
            String modelDesc,
            String modelType,
            String readDbType,
            String writeDbType,
            boolean appendCriteria,
            ReadInfo readInfo,
            List<FieldMeta> fields,
            List<ParamMeta> params) {

        public SingleModelMeta {
            fields = fields == null ? List.of() : List.copyOf(fields);
            params = params == null ? List.of() : List.copyOf(params);
        }
    }

    public record CompositeFieldMeta(String key, String alias, String label, String type, String desc,
                                     boolean hide, String singleModelCode) {
    }

    public record DubParamMeta(String param, String paramType, String desc, String calcMethod, String fieldName) {
    }

    public record JoinEdge(String indexInfo, String indexInfo2, List<String> appJoinKey,
                           List<String> appJoinKey2, String joinType) {
        public JoinEdge {
            appJoinKey = appJoinKey == null ? List.of() : List.copyOf(appJoinKey);
            appJoinKey2 = appJoinKey2 == null ? List.of() : List.copyOf(appJoinKey2);
        }
    }

    public record CompositeModelMeta(
            String modelCode,
            String classInfoId,
            String modelName,
            String modelDesc,
            String indLevel,
            List<CompositeFieldMeta> fields,
            List<DubParamMeta> params,
            List<JoinEdge> joins) {

        public CompositeModelMeta {
            fields = fields == null ? List.of() : List.copyOf(fields);
            params = params == null ? List.of() : List.copyOf(params);
            joins = joins == null ? List.of() : List.copyOf(joins);
        }
    }
}
