package com.jxrisk.app.features.threelist;

import com.jxrisk.ext.api.EntityDeleteGuardExt;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Delete guard blocking master-data asset deletion when the asset is referenced by
 * {@code tag_three_list} detail records. Denial is translated by master-data services
 * into {@code ENTITY_DELETE_BLOCKED} (61001 / HTTP 409).
 */
@Component
@ConditionalOnProperty(name = "features.threelist.enabled", havingValue = "true", matchIfMissing = true)
public class ThreeListDeleteGuard implements EntityDeleteGuardExt {

    public static final String ENTITY_TYPE_ASSET = "ASSET";

    private final ThreeListRepository repository;

    public ThreeListDeleteGuard(ThreeListRepository repository) {
        this.repository = repository;
    }

    @Override
    public String entityType() {
        return ENTITY_TYPE_ASSET;
    }

    @Override
    public GuardDecision beforeDelete(DeleteContext context) {
        if (context == null || context.entityType() == null || context.entityId() == null
                || context.entityId().isBlank()) {
            return GuardDecision.allow();
        }
        if (!ENTITY_TYPE_ASSET.equalsIgnoreCase(context.entityType())) {
            return GuardDecision.allow();
        }
        if (repository.existsListItemBySecId(context.entityId().trim())) {
            return GuardDecision.deny("标的已被三单明细引用，禁止删除: " + context.entityId());
        }
        return GuardDecision.allow();
    }
}
