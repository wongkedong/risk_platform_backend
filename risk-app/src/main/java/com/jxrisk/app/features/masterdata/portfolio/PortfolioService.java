package com.jxrisk.app.features.masterdata.portfolio;

import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.app.platform.event.DomainEventPublisher;
import com.jxrisk.ext.api.DomainEvent;
import com.jxrisk.ext.api.EntityDeleteGuardExt;
import com.jxrisk.ext.api.ErrorCode;
import com.jxrisk.ext.api.PageResult;
import com.jxrisk.ext.api.masterdata.PortfolioQueryCriteria;
import com.jxrisk.ext.api.masterdata.PortfolioSummary;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Portfolio master-data service. Publishes {@code MASTERDATA_PORTFOLIO_CHANGED} after
 * commit and invokes all delete guards before deleting a portfolio.
 */
@Service
public class PortfolioService {

    public static final String EVENT_PORTFOLIO_CHANGED = "MASTERDATA_PORTFOLIO_CHANGED";
    public static final String ENTITY_TYPE_PORTFOLIO = "PORTFOLIO";

    private static final String TENANT_ID = "default";
    private static final List<String> PORTFOLIO_TABLES = List.of(
            "dwd_ptl_info", "tag_ptl_info", "dwd_ptl_open_plan");

    private final PortfolioRepository portfolioRepository;
    private final List<EntityDeleteGuardExt> deleteGuards;
    private final DomainEventPublisher domainEventPublisher;

    public PortfolioService(PortfolioRepository portfolioRepository,
                            List<EntityDeleteGuardExt> deleteGuards,
                            DomainEventPublisher domainEventPublisher) {
        this.portfolioRepository = portfolioRepository;
        this.deleteGuards = deleteGuards == null ? List.of() : List.copyOf(deleteGuards);
        this.domainEventPublisher = domainEventPublisher;
    }

    public PageResult<PortfolioView> pagePortfolios(String keyword, LocalDate bizDate, int pageNo, int pageSize) {
        int safePageNo = Math.max(1, pageNo);
        int safePageSize = Math.max(1, Math.min(200, pageSize));
        long total = portfolioRepository.count(keyword, bizDate);
        int offset = (safePageNo - 1) * safePageSize;
        List<PortfolioRepository.PortfolioRow> rows =
                portfolioRepository.findPage(keyword, bizDate, offset, safePageSize);
        List<PortfolioView> items = new ArrayList<>(rows.size());
        for (PortfolioRepository.PortfolioRow row : rows) {
            items.add(toView(row));
        }
        return PageResult.of(items, total, safePageNo, safePageSize);
    }

    public PortfolioView getPortfolio(String portId, LocalDate bizDate) {
        return toView(requirePortfolio(portId, bizDate));
    }

    public List<PortfolioRepository.PortfolioOption> listOptions() {
        return portfolioRepository.findOptions();
    }

    @Transactional
    public PortfolioView createPortfolio(PortfolioRequest request, String operator) {
        if (request == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "组合信息不能为空");
        }
        String portId = request.portId() == null || request.portId().isBlank()
                ? "PTL" + UUID.randomUUID().toString().replace("-", "").substring(0, 29)
                : request.portId().trim();
        if (portId.length() > 64) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "组合代码长度不能超过 64");
        }
        LocalDate startDate = request.startDate() == null ? LocalDate.now() : request.startDate();
        if (portfolioRepository.findById(portId, startDate) != null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "组合代码已存在: " + portId);
        }
        LocalDateTime now = LocalDateTime.now();
        PortfolioRepository.PortfolioRow row = fromRequest(portId, startDate, request, null, operator, now);
        portfolioRepository.insert(row, operator);
        publishPortfolioChanged(operator, "CREATE", portId, startDate);
        return toView(row);
    }

    @Transactional
    public PortfolioView updatePortfolio(String portId, PortfolioRequest request, String operator) {
        if (portId == null || portId.isBlank()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "组合代码不能为空");
        }
        LocalDate lookupDate = request != null && request.startDate() != null
                ? request.startDate() : LocalDate.now();
        PortfolioRepository.PortfolioRow existing = requirePortfolio(portId, lookupDate);
        PortfolioRequest update = request == null
                ? new PortfolioRequest(null, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null, null)
                : request;
        LocalDate startDate = existing.startDate() == null ? LocalDate.now() : existing.startDate();
        LocalDateTime now = LocalDateTime.now();
        PortfolioRepository.PortfolioRow merged = fromRequest(portId, startDate, update, existing, operator, now);
        portfolioRepository.update(merged, operator);
        publishPortfolioChanged(operator, "UPDATE", portId, startDate);
        return toView(merged);
    }

    @Transactional
    public Map<String, Object> deletePortfolio(String portId, LocalDate bizDate, String operator) {
        PortfolioRepository.PortfolioRow existing = requirePortfolio(portId, bizDate);
        invokeDeleteGuards(portId, operator);
        portfolioRepository.delete(portId, existing.startDate());
        publishPortfolioChanged(operator, "DELETE", portId, existing.startDate());
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("portId", portId);
        result.put("deleted", true);
        return result;
    }

    public List<PortfolioSummary> findSummaries(Iterable<String> portIds, LocalDate bizDate) {
        if (portIds == null) {
            return List.of();
        }
        List<String> idList = new ArrayList<>();
        for (String portId : portIds) {
            if (portId != null && !portId.isBlank()) {
                idList.add(portId.trim());
            }
        }
        LocalDate effectiveDate = bizDate == null ? LocalDate.now() : bizDate;
        List<PortfolioRepository.PortfolioRow> rows =
                portfolioRepository.findByIds(idList, effectiveDate);
        List<PortfolioSummary> summaries = new ArrayList<>(rows.size());
        for (PortfolioRepository.PortfolioRow row : rows) {
            summaries.add(new PortfolioSummary(
                    row.portId(),
                    row.portName(),
                    row.portType(),
                    row.managers(),
                    row.riskLevel(),
                    row.agency(),
                    row.saleArea(),
                    row.assistManagers(),
                    row.startDate(),
                    row.endDate(),
                    effectiveDate));
        }
        return List.copyOf(summaries);
    }

    public List<PortfolioSummary> findSummaries(PortfolioQueryCriteria criteria) {
        if (criteria == null) {
            return List.of();
        }
        LocalDate effectiveDate = criteria.bizDate() == null ? LocalDate.now() : criteria.bizDate();
        String keyword = criteria.keyword() == null || criteria.keyword().isBlank()
                ? null : criteria.keyword().trim();
        List<PortfolioRepository.PortfolioRow> rows =
                portfolioRepository.findPage(keyword, effectiveDate, 0, 2000);
        List<PortfolioSummary> summaries = new ArrayList<>();
        for (PortfolioRepository.PortfolioRow row : rows) {
            if (!matchesCriteria(row, criteria)) {
                continue;
            }
            summaries.add(new PortfolioSummary(
                    row.portId(),
                    row.portName(),
                    row.portType(),
                    row.managers(),
                    row.riskLevel(),
                    row.agency(),
                    row.saleArea(),
                    row.assistManagers(),
                    row.startDate(),
                    row.endDate(),
                    effectiveDate));
        }
        return List.copyOf(summaries);
    }

    private static boolean matchesCriteria(PortfolioRepository.PortfolioRow row,
                                           PortfolioQueryCriteria criteria) {
        if (criteria.portId() != null && !criteria.portId().isBlank()
                && !criteria.portId().trim().equals(row.portId())) {
            return false;
        }
        if (criteria.portIds() != null && !criteria.portIds().isEmpty()
                && criteria.portIds().stream().noneMatch(id -> id != null && id.trim().equals(row.portId()))) {
            return false;
        }
        if (criteria.portType() != null && !criteria.portType().isBlank()
                && !criteria.portType().trim().equals(row.portType())) {
            return false;
        }
        if (criteria.riskLevel() != null && !criteria.riskLevel().isBlank()
                && !criteria.riskLevel().trim().equals(row.riskLevel())) {
            return false;
        }
        if (criteria.managerName() != null && !criteria.managerName().isBlank()
                && (row.managers() == null || !row.managers().contains(criteria.managerName().trim()))) {
            return false;
        }
        if (criteria.agency() != null && !criteria.agency().isBlank()
                && (row.agency() == null || row.agency().stream()
                .noneMatch(item -> item != null && item.contains(criteria.agency().trim())))) {
            return false;
        }
        if (criteria.startDate() != null && row.endDate() != null
                && row.endDate().isBefore(criteria.startDate())) {
            return false;
        }
        if (criteria.endDate() != null && row.startDate() != null
                && row.startDate().isAfter(criteria.endDate())) {
            return false;
        }
        return true;
    }

    private PortfolioRepository.PortfolioRow requirePortfolio(String portId, LocalDate bizDate) {
        if (portId == null || portId.isBlank()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "组合代码不能为空");
        }
        PortfolioRepository.PortfolioRow row = portfolioRepository.findById(portId.trim(), bizDate);
        if (row == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "组合不存在: " + portId);
        }
        return row;
    }

    private void invokeDeleteGuards(String portId, String operator) {
        for (EntityDeleteGuardExt guard : deleteGuards) {
            if (guard == null) {
                continue;
            }
            EntityDeleteGuardExt.GuardDecision decision = guard.beforeDelete(
                    new EntityDeleteGuardExt.DeleteContext(ENTITY_TYPE_PORTFOLIO, portId, operator, TENANT_ID));
            if (decision != null && !decision.allowed()) {
                String reason = decision.reason() == null || decision.reason().isBlank()
                        ? ErrorCode.ENTITY_DELETE_BLOCKED.defaultMessage() : decision.reason();
                throw new PlatformException(ErrorCode.ENTITY_DELETE_BLOCKED, reason);
            }
        }
    }

    private void publishPortfolioChanged(String operator, String operation, String portId, LocalDate bizDate) {
        String date = (bizDate == null ? LocalDate.now() : bizDate).toString();
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("operation", operation);
        payload.put("portId", portId);
        payload.put("operatorId", operator);
        payload.put("affectedResources", PORTFOLIO_TABLES);
        payload.put("affectedBizDates", List.of(date));
        domainEventPublisher.publishAfterCommit(new DomainEvent(
                UUID.randomUUID().toString().replace("-", ""),
                EVENT_PORTFOLIO_CHANGED,
                "MASTERDATA",
                DomainEvent.STATE_SUCCEEDED,
                TENANT_ID,
                date,
                PORTFOLIO_TABLES,
                PORTFOLIO_TABLES,
                PORTFOLIO_TABLES,
                Instant.now(),
                payload));
    }

    private static PortfolioRepository.PortfolioRow fromRequest(String portId,
                                                                LocalDate startDate,
                                                                PortfolioRequest request,
                                                                PortfolioRepository.PortfolioRow existing,
                                                                String operator,
                                                                LocalDateTime now) {
        return new PortfolioRepository.PortfolioRow(
                portId,
                pick(request.portName(), existing == null ? null : existing.portName()),
                pick(request.portRe(), existing == null ? null : existing.portRe()),
                pick(request.ccy(), existing == null ? null : existing.ccy()),
                pick(request.investType(), existing == null ? null : existing.investType()),
                pick(request.portType(), existing == null ? null : existing.portType()),
                pick(request.managers(), existing == null ? null : existing.managers()),
                pick(request.riskLevel(), existing == null ? null : existing.riskLevel()),
                request.vdate() != null ? request.vdate() : existing == null ? null : existing.vdate(),
                request.mdate() != null ? request.mdate() : existing == null ? null : existing.mdate(),
                existing == null ? startDate : existing.startDate(),
                request.endDate() != null ? request.endDate() : existing == null ? null : existing.endDate(),
                pickList(request.agency(), existing == null ? List.of() : existing.agency()),
                pickList(request.saleArea(), existing == null ? List.of() : existing.saleArea()),
                pickList(request.assistManagers(),
                        existing == null ? List.of() : existing.assistManagers()),
                request.initNetAsset() != null ? request.initNetAsset()
                        : existing == null ? BigDecimal.ZERO : existing.initNetAsset(),
                pick(request.conBenchmark(), existing == null ? null : existing.conBenchmark()),
                pick(request.conBenchmarkUp(), existing == null ? null : existing.conBenchmarkUp()),
                pick(request.conBenchmarkDown(), existing == null ? null : existing.conBenchmarkDown()),
                request.conBenchmarkDownLegacy() != null ? request.conBenchmarkDownLegacy()
                        : existing == null ? BigDecimal.ZERO : existing.conBenchmarkDownLegacy(),
                pick(request.portSeries(), existing == null ? null : existing.portSeries()),
                pick(request.parentPortId(), existing == null ? null : existing.parentPortId()),
                pick(request.caledarType(), existing == null ? null : existing.caledarType()),
                pick(request.spvInRategy(), existing == null ? null : existing.spvInRategy()),
                pick(request.brandType(), existing == null ? null : existing.brandType()),
                pick(request.productType(), existing == null ? null : existing.productType()),
                pick(request.productDetailType(), existing == null ? null : existing.productDetailType()),
                pick(request.productForm(), existing == null ? null : existing.productForm()),
                pick(request.evaluateProvidingFrequency(),
                        existing == null ? null : existing.evaluateProvidingFrequency()),
                pick(request.cashManagement(), existing == null ? null : existing.cashManagement()),
                pick(request.warehouseConstruction(),
                        existing == null ? null : existing.warehouseConstruction()),
                pick(request.singleInvestment(), existing == null ? null : existing.singleInvestment()),
                existing == null ? operator : existing.createUser(),
                existing == null ? now : existing.createTime(),
                operator,
                now);
    }

    private static String pick(String requested, String existing) {
        return requested != null ? requested : existing;
    }

    private static List<String> pickList(List<String> requested, List<String> existing) {
        return requested != null ? List.copyOf(requested) : existing;
    }

    private static PortfolioView toView(PortfolioRepository.PortfolioRow row) {
        return new PortfolioView(
                row.portId(), row.portName(), row.portRe(), row.ccy(), row.investType(), row.portType(),
                row.managers(), row.riskLevel(), row.vdate(), row.mdate(), row.startDate(), row.endDate(),
                row.agency(), row.saleArea(), row.assistManagers(), row.initNetAsset(),
                row.conBenchmark(), row.conBenchmarkUp(), row.conBenchmarkDown(),
                row.conBenchmarkDownLegacy(), row.portSeries(), row.parentPortId(), row.caledarType(),
                row.spvInRategy(), row.brandType(), row.productType(), row.productDetailType(),
                row.productForm(), row.evaluateProvidingFrequency(), row.cashManagement(),
                row.warehouseConstruction(), row.singleInvestment(), row.createUser(), row.createTime(),
                row.updateUser(), row.updateTime());
    }

    public record PortfolioRequest(String portId,
                                   String portName,
                                   String portRe,
                                   String ccy,
                                   String investType,
                                   String portType,
                                   String managers,
                                   String riskLevel,
                                   LocalDate vdate,
                                   LocalDate mdate,
                                   LocalDate startDate,
                                   LocalDate endDate,
                                   List<String> agency,
                                   List<String> saleArea,
                                   List<String> assistManagers,
                                   BigDecimal initNetAsset,
                                   String conBenchmark,
                                   String conBenchmarkUp,
                                   String conBenchmarkDown,
                                   BigDecimal conBenchmarkDownLegacy,
                                   String portSeries,
                                   String parentPortId,
                                   String caledarType,
                                   String spvInRategy,
                                   String brandType,
                                   String productType,
                                   String productDetailType,
                                   String productForm,
                                   String evaluateProvidingFrequency,
                                   String cashManagement,
                                   String warehouseConstruction,
                                   String singleInvestment) {
    }

    public record PortfolioView(String portId,
                                String portName,
                                String portRe,
                                String ccy,
                                String investType,
                                String portType,
                                String managers,
                                String riskLevel,
                                LocalDate vdate,
                                LocalDate mdate,
                                LocalDate startDate,
                                LocalDate endDate,
                                List<String> agency,
                                List<String> saleArea,
                                List<String> assistManagers,
                                BigDecimal initNetAsset,
                                String conBenchmark,
                                String conBenchmarkUp,
                                String conBenchmarkDown,
                                BigDecimal conBenchmarkDownLegacy,
                                String portSeries,
                                String parentPortId,
                                String caledarType,
                                String spvInRategy,
                                String brandType,
                                String productType,
                                String productDetailType,
                                String productForm,
                                String evaluateProvidingFrequency,
                                String cashManagement,
                                String warehouseConstruction,
                                String singleInvestment,
                                String createUser,
                                LocalDateTime createTime,
                                String updateUser,
                                LocalDateTime updateTime) {
    }
}
