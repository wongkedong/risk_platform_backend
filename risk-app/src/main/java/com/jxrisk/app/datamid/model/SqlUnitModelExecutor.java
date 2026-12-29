package com.jxrisk.app.datamid.model;

import com.jxdatamid.spi.dialect.DataSourceConfig;
import com.jxdatamid.spi.dialect.DataSourceType;
import com.jxdatamid.spi.model.ExecutionContext;
import com.jxdatamid.spi.model.TabularResult;
import com.jxrisk.app.datamid.datasource.DataSourceRegistry;
import com.jxrisk.app.datamid.datasource.DbTypeMapper;
import com.jxrisk.app.datamid.security.SqlSafetyValidator;
import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.ext.api.ErrorCode;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * SQL unit model execution engine: reads metadata, renders template with safe binding and executes
 * through the matching dialect plugin.
 */
@Component
public class SqlUnitModelExecutor {

    private final MetadataRepository metadataRepository;
    private final DataSourceRegistry dataSourceRegistry;
    private final SqlTemplateRenderer templateRenderer;

    public SqlUnitModelExecutor(MetadataRepository metadataRepository,
                                DataSourceRegistry dataSourceRegistry,
                                SqlTemplateRenderer templateRenderer) {
        this.metadataRepository = metadataRepository;
        this.dataSourceRegistry = dataSourceRegistry;
        this.templateRenderer = templateRenderer;
    }

    public TabularResult execute(String modelCode, ExecutionContext context, List<String> selectedFields,
                                 int offset, int pageSize) {
        MetadataRepository.SingleModelMeta model = metadataRepository.findSingleModel(modelCode)
                .orElseThrow(() -> new PlatformException(ErrorCode.MODEL_NOT_FOUND, "模型不存在: " + modelCode));
        MetadataRepository.ReadInfo readInfo = model.readInfo();
        if (readInfo == null || readInfo.sql() == null || readInfo.sql().isBlank()) {
            throw new PlatformException(ErrorCode.MODEL_NOT_FOUND, "模型未配置只读 SQL: " + modelCode);
        }
        String dataSourceId = readInfo.dataSourceId();
        if (dataSourceId == null || dataSourceId.isBlank()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "模型未配置数据源: " + modelCode);
        }
        // Reject unsupported dialects declared by model/readinfo metadata (e.g. POSTGRESQL stub) before touching data sources.
        String declaredDbType = readInfo.dbType() != null && !readInfo.dbType().isBlank()
                ? readInfo.dbType() : model.readDbType();
        DataSourceType declaredType = DbTypeMapper.fromLegacy(declaredDbType);
        if (declaredType != DataSourceType.UNKNOWN
                && declaredType != DataSourceType.MYSQL
                && declaredType != DataSourceType.CLICKHOUSE) {
            throw new PlatformException(ErrorCode.UNSUPPORTED_DIALECT,
                    "不支持的数据库方言: " + declaredType + " (UNSUPPORTED_DIALECT)");
        }
        DataSourceConfig config = dataSourceRegistry.resolveConfig(dataSourceId);
        // fail fast with 20003 for unsupported dialects (e.g. POSTGRESQL stub)
        dataSourceRegistry.dialectFor(config.type());

        Map<String, Object> params = new LinkedHashMap<>();
        if (context.params() != null) {
            params.putAll(context.params());
        }
        if (context.sqlParams() != null) {
            params.putAll(context.sqlParams());
        }

        List<SqlTemplateRenderer.ParamSpec> specs = toParamSpecs(model.params());
        SqlTemplateRenderer.RenderedSql rendered = templateRenderer.render(
                readInfo.sql(), params, specs, selectedFields, model.appendCriteria());

        TabularResult result = dataSourceRegistry.queryReadOnly(
                dataSourceId,
                rendered.sql(),
                rendered.boundParams(),
                offset,
                pageSize,
                context.maxRows());
        return enrichWithFieldMetadata(result, model.fields());
    }

    private static List<SqlTemplateRenderer.ParamSpec> toParamSpecs(List<MetadataRepository.ParamMeta> params) {
        List<SqlTemplateRenderer.ParamSpec> specs = new ArrayList<>();
        if (params == null) {
            return specs;
        }
        for (MetadataRepository.ParamMeta param : params) {
            if (param == null || param.param() == null || param.param().isBlank()) {
                continue;
            }
            specs.add(new SqlTemplateRenderer.ParamSpec(
                    param.param(),
                    param.paramType(),
                    param.criteriaLeft(),
                    param.calcMethod(),
                    param.defaultValue(),
                    param.mustNotEmpty()));
        }
        return specs;
    }

    static TabularResult enrichWithFieldMetadata(TabularResult result, List<MetadataRepository.FieldMeta> fields) {
        if (result == null || fields == null || fields.isEmpty() || result.columns().isEmpty()) {
            return result;
        }
        Map<String, MetadataRepository.FieldMeta> lookup = new LinkedHashMap<>();
        for (MetadataRepository.FieldMeta field : fields) {
            if (field == null || field.key() == null || field.key().isBlank()) {
                continue;
            }
            String key = field.key().trim().toLowerCase(Locale.ROOT);
            lookup.putIfAbsent(key, field);
            int dot = key.lastIndexOf('.');
            if (dot >= 0) {
                lookup.putIfAbsent(key.substring(dot + 1), field);
            }
        }
        List<TabularResult.ColumnMeta> columns = new ArrayList<>(result.columns().size());
        for (TabularResult.ColumnMeta column : result.columns()) {
            MetadataRepository.FieldMeta field = lookup.get(column.name().toLowerCase(Locale.ROOT));
            if (field == null) {
                columns.add(column);
            } else {
                String label = field.label() != null && !field.label().isBlank() ? field.label() : column.label();
                String comment = column.comment() != null ? column.comment() : field.desc();
                columns.add(new TabularResult.ColumnMeta(
                        column.name(), label, column.typeName(), column.nullable(),
                        column.precision(), column.scale(), column.length(), comment));
            }
        }
        return new TabularResult(columns, result.rows(), result.totalRows(), result.truncated(), result.metrics());
    }
}
