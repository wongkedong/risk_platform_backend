package com.jxrisk.app.features.masterdata.asset;

import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.app.platform.event.DomainEventPublisher;
import com.jxrisk.ext.api.DomainEvent;
import com.jxrisk.ext.api.ErrorCode;
import com.jxrisk.ext.api.masterdata.MasterDataAssetCommand;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Default implementation of {@link MasterDataAssetCommand}. Owns write-back to
 * {@code dwd_ast_info}, fills audit fields and publishes {@code MASTERDATA_ASSET_CHANGED}
 * after transaction commit so metadata caches are invalidated accurately.
 */
@Component
public class MasterDataAssetCommandImpl implements MasterDataAssetCommand {

    private static final String TENANT_ID = "default";
    private static final List<String> ASSET_TABLES = List.of("dwd_ast_info");

    private final AssetRepository assetRepository;
    private final DomainEventPublisher domainEventPublisher;

    public MasterDataAssetCommandImpl(AssetRepository assetRepository,
                                      DomainEventPublisher domainEventPublisher) {
        this.assetRepository = assetRepository;
        this.domainEventPublisher = domainEventPublisher;
    }

    @Override
    @Transactional
    public void updateFiveLevelAttributes(FiveLevelAttributes attributes) {
        if (attributes == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "资产回写参数不能为空");
        }
        if (attributes.secId() == null || attributes.secId().isBlank()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "资产代码不能为空");
        }
        if ((attributes.periodReviewRes() == null || attributes.periodReviewRes().isBlank())
                && (attributes.assetRiskLvlCode() == null || attributes.assetRiskLvlCode().isBlank())) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "五级分类属性不能全部为空");
        }
        LocalDate bizDate = attributes.bizDate() == null ? LocalDate.now() : attributes.bizDate();
        String operator = attributes.operator() == null || attributes.operator().isBlank()
                ? "system" : attributes.operator().trim();
        assetRepository.updateFiveLevelAttributes(attributes.secId().trim(), bizDate,
                attributes.periodReviewRes(), attributes.assetRiskLvlCode(), operator);

        String date = bizDate.toString();
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("operation", "FIVE_LEVEL_WRITEBACK");
        payload.put("secId", attributes.secId().trim());
        payload.put("operatorId", operator);
        payload.put("affectedResources", ASSET_TABLES);
        payload.put("affectedBizDates", List.of(date));
        domainEventPublisher.publishAfterCommit(new DomainEvent(
                UUID.randomUUID().toString().replace("-", ""),
                AssetService.EVENT_ASSET_CHANGED,
                "MASTERDATA",
                DomainEvent.STATE_SUCCEEDED,
                TENANT_ID,
                date,
                ASSET_TABLES,
                ASSET_TABLES,
                ASSET_TABLES,
                Instant.now(),
                payload));
    }
}
