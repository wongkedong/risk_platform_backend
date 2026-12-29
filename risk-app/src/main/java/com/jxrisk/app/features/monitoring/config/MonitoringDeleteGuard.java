package com.jxrisk.app.features.monitoring.config;

import com.jxrisk.ext.api.EntityDeleteGuardExt;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Delete guard protecting master-data portfolios/packages and assets referenced by
 * monitoring configuration tables ({@code li_portfolio_indicator} and
 * {@code li_individ_asset_del}). Denial is translated by master-data services into
 * {@code ENTITY_DELETE_BLOCKED} (61001 / HTTP 409).
 */
@Component
@ConditionalOnProperty(name = "features.monitoring.enabled", havingValue = "true", matchIfMissing = true)
public class MonitoringDeleteGuard implements EntityDeleteGuardExt {

    public static final String ENTITY_TYPE_PORTFOLIO = "PORTFOLIO";
    public static final String ENTITY_TYPE_ASSET = "ASSET";

    private final IndividuationRepository individuationRepository;

    public MonitoringDeleteGuard(IndividuationRepository individuationRepository) {
        this.individuationRepository = individuationRepository;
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
        String entityId = context.entityId().trim();
        if (ENTITY_TYPE_PORTFOLIO.equalsIgnoreCase(context.entityType())) {
            if (individuationRepository.existsPortfolioIndicatorReference(entityId)) {
                return GuardDecision.deny("组合已被组合监控指标引用，禁止删除: " + entityId);
            }
            if (individuationRepository.existsAssetDelReference(entityId, null, true)) {
                return GuardDecision.deny("组合已被个性化剔除资产规则引用，禁止删除: " + entityId);
            }
        } else if (ENTITY_TYPE_ASSET.equalsIgnoreCase(context.entityType())) {
            if (individuationRepository.existsAssetDelReference(null, entityId, false)) {
                return GuardDecision.deny("标的已被个性化剔除资产规则引用，禁止删除: " + entityId);
            }
        }
        return GuardDecision.allow();
    }
}
