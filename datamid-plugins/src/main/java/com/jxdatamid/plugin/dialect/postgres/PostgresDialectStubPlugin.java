package com.jxdatamid.plugin.dialect.postgres;

import com.jxdatamid.spi.dialect.DataSourceConfig;
import com.jxdatamid.spi.dialect.DataSourceDialectSpi;
import com.jxdatamid.spi.dialect.DataSourceType;
import com.jxdatamid.spi.model.TabularResult;

import java.util.List;
import java.util.Map;

/**
 * PostgreSQL dialect stub: only the enum value and explicit UNSUPPORTED_DIALECT behaviour are kept in Phase 1.
 */
public class PostgresDialectStubPlugin implements DataSourceDialectSpi {

    private static final String MESSAGE = "UNSUPPORTED_DIALECT: POSTGRESQL dialect is not supported in Phase 1";

    @Override
    public DataSourceType supportedType() {
        return DataSourceType.POSTGRESQL;
    }

    @Override
    public ConnectionTestResult testConnection(DataSourceConfig config) {
        throw new UnsupportedOperationException(MESSAGE);
    }

    @Override
    public List<TabularResult.ColumnMeta> probeMetadata(DataSourceConfig config, String probeSql) {
        throw new UnsupportedOperationException(MESSAGE);
    }

    @Override
    public TabularResult queryReadOnly(DataSourceConfig config, String sql, Map<String, Object> namedParams,
                                       int offset, int pageSize, long maxRows) {
        throw new UnsupportedOperationException(MESSAGE);
    }

    @Override
    public BatchWriteResult batchWrite(DataSourceConfig config, BatchWritePlan writePlan) {
        throw new UnsupportedOperationException(MESSAGE);
    }
}
