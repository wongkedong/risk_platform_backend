package com.jxrisk.app.features.fivelevel;

import com.jxrisk.ext.api.EntityDeleteGuardExt;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Delete guard blocking asset deletion when the asset is referenced by
 * {@code tag_five_classify} classification records.
 */
@Component
@ConditionalOnProperty(name = "features.fivelevel.enabled", havingValue = "true", matchIfMissing = true)
public class FiveLevelDeleteGuard implements EntityDeleteGuardExt {

    public static final String ENTITY_TYPE_ASSET = "ASSET";

    private final FiveLevelRepository repository;

    public FiveLevelDeleteGuard(FiveLevelRepository repository) {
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
        if (repository.existsClassifyBySecId(context.entityId().trim())) {
            return GuardDecision.deny("标的已被五级分类记录引用，禁止删除: " + context.entityId());
        }
        return GuardDecision.allow();
    }
}
