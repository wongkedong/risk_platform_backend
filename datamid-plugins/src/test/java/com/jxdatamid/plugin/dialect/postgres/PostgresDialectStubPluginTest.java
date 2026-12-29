package com.jxdatamid.plugin.dialect.postgres;

import com.jxdatamid.spi.dialect.DataSourceConfig;
import com.jxdatamid.spi.dialect.DataSourceType;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PostgresDialectStubPluginTest {

    private static final DataSourceConfig CONFIG = new DataSourceConfig(
            "ds-pg", "pg", DataSourceType.POSTGRESQL,
            "jdbc:postgresql://127.0.0.1:5432/cebrisk", "pg", "secret", 4, 0, true, 5000L, Map.of());

    @Test
    void postgresIsOnlyAnUnsupportedStub() {
        PostgresDialectStubPlugin plugin = new PostgresDialectStubPlugin();
        assertThat(plugin.supportedType()).isEqualTo(DataSourceType.POSTGRESQL);

        assertThatThrownBy(() -> plugin.testConnection(CONFIG))
                .isInstanceOf(UnsupportedOperationException.class)
                .hasMessageContaining("UNSUPPORTED_DIALECT");
        assertThatThrownBy(() -> plugin.probeMetadata(CONFIG, "SELECT 1"))
                .isInstanceOf(UnsupportedOperationException.class)
                .hasMessageContaining("UNSUPPORTED_DIALECT");
        assertThatThrownBy(() -> plugin.queryReadOnly(CONFIG, "SELECT 1", Map.of(), 0, 10, 100))
                .isInstanceOf(UnsupportedOperationException.class)
                .hasMessageContaining("UNSUPPORTED_DIALECT");
        assertThatThrownBy(() -> plugin.batchWrite(CONFIG, null))
                .isInstanceOf(UnsupportedOperationException.class)
                .hasMessageContaining("UNSUPPORTED_DIALECT");
    }
}
