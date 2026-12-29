package com.jxrisk.app.features.monitoring.config;

import com.jxdatamid.plugin.dialect.clickhouse.ClickHouseCollapseWriter;
import com.jxdatamid.spi.dialect.DataSourceDialectSpi;
import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.ext.api.DomainEvent;
import com.jxrisk.ext.api.ErrorCode;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.sql.Timestamp;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Synchronizes committed {@code li_specific_asset_type} changes from MySQL (SSOT) to
 * ClickHouse through {@link ClickHouseCollapseWriter}. Runs strictly AFTER_COMMIT so
 * rolled-back transactions never touch ClickHouse.
 */
@Component
@ConditionalOnProperty(name = "features.monitoring.enabled", havingValue = "true", matchIfMissing = true)
public class SpecificAssetCkSyncListener {

    public static final String CK_TABLE = "li_specific_asset_type";

    private final SpecificAssetRepository repository;
    private final ClickHouseCollapseWriter collapseWriter;

    public SpecificAssetCkSyncListener(SpecificAssetRepository repository,
                                       @Qualifier("clickHouseCollapseWriter")
                                       ClickHouseCollapseWriter collapseWriter) {
        this.repository = repository;
        this.collapseWriter = collapseWriter;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onDomainEvent(DomainEvent event) {
        if (event == null || !DomainEvent.EVENT_SPECIFIC_ASSET_CHANGED.equals(event.eventType())) {
            return;
        }
        Object specificIdValue = event.payload() == null ? null : event.payload().get("specificId");
        if (specificIdValue == null || String.valueOf(specificIdValue).isBlank()) {
            return;
        }
        synchronize(String.valueOf(specificIdValue).trim());
    }

    public void synchronize(String specificId) {
        SpecificAssetRepository.SpecificAssetRow row = repository.findById(specificId);
        if (row == null) {
            return;
        }
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("SPECIFIC_ID", row.specificId());
        values.put("BRANCH", row.branch() == null ? 0 : row.branch());
        values.put("TYPE_1", row.type1());
        values.put("TYPE_2", row.type2());
        values.put("TYPE_3", row.type3());
        values.put("TYPE_4", row.type4());
        values.put("FINPROD_ID", row.finprodId());
        values.put("IS_BADASSET", row.isBadasset());
        values.put("IS_UNLISTEDEQUITY", row.isUnlistedequity());
        values.put("IS_REGULATION", row.isRegulation());
        values.put("CREATE_USER", row.createUser());
        values.put("CREATE_DEPT", row.createDept());
        values.put("CREATE_TIME", row.createTime() == null ? null : Timestamp.valueOf(row.createTime()));
        values.put("UPDATE_USER", row.updateUser());
        values.put("UPDATE_TIME", row.updateTime() == null ? null : Timestamp.valueOf(row.updateTime()));
        values.put("IS_CREDIT_ASSET", row.isCreditAsset());
        values.put("IS_FLOW_LIMITED", row.isFlowLimited());
        values.put("IS_EARLY_WITHDRAWALS", row.isEarlyWithdrawals());

        DataSourceDialectSpi.BatchWritePlan plan = new DataSourceDialectSpi.BatchWritePlan(
                CK_TABLE,
                List.of("SPECIFIC_ID"),
                SpecificAssetRepository.WRITE_COLUMNS,
                List.of(values),
                DataSourceDialectSpi.BatchWritePlan.WriteOperation.UPSERT,
                1,
                true);
        DataSourceDialectSpi.BatchWriteResult result = collapseWriter.write(plan);
        if (result == null || !result.committed()) {
            throw new PlatformException(ErrorCode.ETL_WRITE_FAILED,
                    "特定资产类型同步 ClickHouse 失败: "
                            + (result == null ? "无返回" : result.errorMessage()));
        }
    }
}
