package com.jxrisk.ext.api.masterdata;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

/**
 * Optional filter criteria for querying portfolio summaries through
 * {@link MasterDataReadContract#findPortfoliosByCriteria(PortfolioQueryCriteria)}.
 * All fields are optional; {@code null} or blank values are ignored.
 */
public record PortfolioQueryCriteria(
        String keyword,
        String portId,
        String portType,
        String riskLevel,
        String managerName,
        String agency,
        Collection<String> portIds,
        LocalDate startDate,
        LocalDate endDate,
        LocalDate bizDate) {

    public PortfolioQueryCriteria {
        portIds = portIds == null ? List.of() : List.copyOf(portIds);
    }

    public static PortfolioQueryCriteria ofBizDate(LocalDate bizDate) {
        return new PortfolioQueryCriteria(null, null, null, null, null, null,
                List.of(), null, null, bizDate);
    }
}
