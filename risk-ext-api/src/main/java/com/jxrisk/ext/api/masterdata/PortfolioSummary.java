package com.jxrisk.ext.api.masterdata;

import java.time.LocalDate;
import java.util.List;

/**
 * Immutable read model snapshot of a portfolio for cross-domain consumption.
 */
public record PortfolioSummary(
        String portId,
        String portName,
        String portType,
        String managerName,
        String riskLevel,
        List<String> agency,
        List<String> saleArea,
        List<String> assistManagers,
        LocalDate startDate,
        LocalDate endDate,
        LocalDate bizDate) {

    public PortfolioSummary {
        agency = agency == null ? List.of() : List.copyOf(agency);
        saleArea = saleArea == null ? List.of() : List.copyOf(saleArea);
        assistManagers = assistManagers == null ? List.of() : List.copyOf(assistManagers);
    }
}
