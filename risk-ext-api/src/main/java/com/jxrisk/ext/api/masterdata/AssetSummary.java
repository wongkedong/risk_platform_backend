package com.jxrisk.ext.api.masterdata;

import java.time.LocalDate;

/**
 * Immutable read model snapshot of a security/asset master record.
 */
public record AssetSummary(
        String secId,
        String secName,
        String secAbbr,
        String secType,
        String secType2,
        String secType3,
        String currency,
        String issuerName,
        String tradeMarket,
        String riskRating,
        LocalDate startDate,
        LocalDate maturityDate) {
}
