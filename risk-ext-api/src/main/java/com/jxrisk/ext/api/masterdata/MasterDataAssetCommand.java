package com.jxrisk.ext.api.masterdata;

import java.time.LocalDate;

/**
 * Public write contract published by the {@code masterdata} slice for downstream slices
 * that need to write restrained asset attributes back to {@code dwd_ast_info} without
 * touching master-data repositories directly (for example five-level classification).
 */
public interface MasterDataAssetCommand {

    /**
     * Writes five-level classification attributes back to the asset record effective on
     * {@code bizDate}. The implementation owns audit fields, event publication and cache
     * invalidation; callers must never write {@code dwd_ast_info} directly.
     */
    void updateFiveLevelAttributes(FiveLevelAttributes attributes);

    /**
     * Command payload for the five-level classification write-back.
     *
     * @param secId             security/asset code
     * @param bizDate           effective business date (defaults to today when null)
     * @param periodReviewRes   five-level classification result code (PERIOD_REVIEW_RES)
     * @param assetRiskLvlCode  asset risk level code (ASET_RISK_LVL_CODE)
     * @param operator          operator user id
     */
    record FiveLevelAttributes(
            String secId,
            LocalDate bizDate,
            String periodReviewRes,
            String assetRiskLvlCode,
            String operator) {
    }
}
