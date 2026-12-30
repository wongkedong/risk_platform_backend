package com.jxrisk.app.features.performance.group;

import com.jxrisk.ext.api.PageResult;
import com.jxrisk.ext.api.masterdata.MasterDataReadContract;
import com.jxrisk.ext.api.masterdata.PortfolioSummary;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Read-only competition group and ranking service. Portfolio master attributes are
 * completed exclusively through {@link MasterDataReadContract}. All numeric metrics stay
 * as {@link java.math.BigDecimal} end to end.
 */
@Service
@ConditionalOnProperty(name = "features.performance.enabled", havingValue = "true", matchIfMissing = true)
public class CompetitionGroupService {

    private final CompetitionGroupRepository repository;
    private final MasterDataReadContract masterDataReadContract;

    public CompetitionGroupService(CompetitionGroupRepository repository,
                                   MasterDataReadContract masterDataReadContract) {
        this.repository = repository;
        this.masterDataReadContract = masterDataReadContract;
    }

    public PageResult<Map<String, Object>> listGroups(String groupId, String keyword, LocalDate validDate,
                                                      int pageNo, int pageSize) {
        int safePage = Math.max(1, pageNo);
        int safeSize = Math.max(1, Math.min(500, pageSize));
        long total = repository.countGroups(groupId, keyword, validDate);
        List<Map<String, Object>> items = new ArrayList<>();
        for (Map<String, Object> row
                : repository.findGroupPage(groupId, keyword, validDate, (safePage - 1) * safeSize, safeSize)) {
            items.add(toCamelView(row));
        }
        return PageResult.of(items, total, safePage, safeSize);
    }

    public List<Map<String, Object>> listFunds(String groupId, LocalDate validDate) {
        List<Map<String, Object>> rows = repository.findFunds(groupId, validDate);
        Set<String> secIds = new LinkedHashSet<>();
        for (Map<String, Object> row : rows) {
            Object secId = row.get("SEC_ID");
            if (secId != null && !String.valueOf(secId).isBlank()) {
                secIds.add(String.valueOf(secId).trim());
            }
        }
        Map<String, PortfolioSummary> portfolios = loadPortfolios(secIds,
                validDate == null ? LocalDate.now() : validDate);
        List<Map<String, Object>> items = new ArrayList<>(rows.size());
        for (Map<String, Object> row : rows) {
            Map<String, Object> view = toCamelView(row);
            Object secId = row.get("SEC_ID");
            PortfolioSummary summary = secId == null ? null : portfolios.get(String.valueOf(secId).trim());
            if (summary != null) {
                if (summary.portName() != null && !summary.portName().isBlank()) {
                    view.put("secName", summary.portName());
                }
                view.put("portfolioName", summary.portName());
                view.put("portType", summary.portType());
                view.put("managerName", summary.managerName());
                view.put("riskLevel", summary.riskLevel());
            } else {
                view.putIfAbsent("portfolioName", view.get("secName"));
            }
            items.add(view);
        }
        return List.copyOf(items);
    }

    public PageResult<Map<String, Object>> listRanks(String portId, LocalDate startDate, LocalDate endDate,
                                                     int pageNo, int pageSize) {
        int safePage = Math.max(1, pageNo);
        int safeSize = Math.max(1, Math.min(500, pageSize));
        long total = repository.countRanks(portId, startDate, endDate);
        List<Map<String, Object>> rows = repository.findRankPage(portId, startDate, endDate,
                (safePage - 1) * safeSize, safeSize);
        Set<String> portIds = new LinkedHashSet<>();
        for (Map<String, Object> row : rows) {
            Object id = row.get("PORT_ID");
            if (id != null && !String.valueOf(id).isBlank()) {
                portIds.add(String.valueOf(id).trim());
            }
        }
        LocalDate bizDate = endDate != null ? endDate : LocalDate.now();
        Map<String, PortfolioSummary> portfolios = loadPortfolios(portIds, bizDate);
        List<Map<String, Object>> items = new ArrayList<>(rows.size());
        for (Map<String, Object> row : rows) {
            Map<String, Object> view = toCamelView(row);
            Object id = row.get("PORT_ID");
            PortfolioSummary summary = id == null ? null : portfolios.get(String.valueOf(id).trim());
            if (summary != null) {
                if (summary.portName() != null && !summary.portName().isBlank()) {
                    view.put("portName", summary.portName());
                }
                view.put("portfolioName", summary.portName());
                view.put("portType", summary.portType());
                view.put("managerName", summary.managerName());
                view.put("riskLevel", summary.riskLevel());
            } else {
                view.putIfAbsent("portfolioName", view.get("portName"));
            }
            items.add(view);
        }
        return PageResult.of(items, total, safePage, safeSize);
    }

    private Map<String, PortfolioSummary> loadPortfolios(Collection<String> portIds, LocalDate bizDate) {
        Map<String, PortfolioSummary> result = new LinkedHashMap<>();
        if (portIds == null || portIds.isEmpty()) {
            return result;
        }
        List<PortfolioSummary> summaries = masterDataReadContract.findPortfoliosByIds(portIds, bizDate);
        if (summaries == null) {
            return result;
        }
        for (PortfolioSummary summary : summaries) {
            if (summary != null && summary.portId() != null) {
                result.put(summary.portId(), summary);
            }
        }
        return result;
    }

    private static Map<String, Object> toCamelView(Map<String, Object> row) {
        Map<String, Object> view = new LinkedHashMap<>();
        if (row == null) {
            return view;
        }
        for (Map.Entry<String, Object> entry : row.entrySet()) {
            String key = entry.getKey();
            if (key == null || "_SIGN".equalsIgnoreCase(key)) {
                continue;
            }
            view.put(snakeToCamel(key), entry.getValue());
        }
        return view;
    }

    private static String snakeToCamel(String key) {
        String[] parts = key.split("_");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            String part = parts[i];
            if (part.isEmpty()) {
                continue;
            }
            if (i == 0) {
                sb.append(part.toLowerCase(Locale.ROOT));
            } else if (Character.isDigit(part.charAt(0))) {
                sb.append(part);
            } else {
                sb.append(Character.toUpperCase(part.charAt(0)));
                if (part.length() > 1) {
                    sb.append(part.substring(1).toLowerCase(Locale.ROOT));
                }
            }
        }
        return sb.toString();
    }
}
