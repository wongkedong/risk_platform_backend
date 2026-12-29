package com.jxrisk.app.features.monitoring.config;

import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.ext.api.ErrorCode;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Portfolio monitoring point and portfolio package service. Validates the indicator
 * reference, fills audit fields and publishes {@code EVENT_MONITORING_RULE_CHANGED}
 * after commit.
 */
@Service
@ConditionalOnProperty(name = "features.monitoring.enabled", havingValue = "true", matchIfMissing = true)
public class PortfolioIndicatorService {

    private static final List<String> INDICATOR_TABLES = List.of("li_portfolio_indicator");
    private static final List<String> PACKAGE_TABLES = List.of(
            "li_portfolio_package", "li_portfolio_package_dtl");
    private static final String DEFAULT_LEVEL = "单组合";

    private final PortfolioIndicatorRepository repository;
    private final IndicatorRepository indicatorRepository;
    private final MonitoringEventPublisher eventPublisher;

    public PortfolioIndicatorService(PortfolioIndicatorRepository repository,
                                     IndicatorRepository indicatorRepository,
                                     MonitoringEventPublisher eventPublisher) {
        this.repository = repository;
        this.indicatorRepository = indicatorRepository;
        this.eventPublisher = eventPublisher;
    }

    public List<Map<String, Object>> listPortfolioIndicators(String portfolioId, String indId) {
        List<Map<String, Object>> items = new ArrayList<>();
        for (PortfolioIndicatorRepository.PortfolioIndicatorRow row
                : repository.findPortfolioIndicators(portfolioId, indId)) {
            items.add(toView(row));
        }
        return List.copyOf(items);
    }

    @Transactional
    public Map<String, Object> bindPortfolioIndicator(PortfolioIndicatorRequest request, String operator) {
        if (request == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "组合监控点不能为空");
        }
        String portfolioId = requireText(request.portfolioId(), "组合代码不能为空");
        String indId = requireText(request.indId(), "指标编号不能为空");
        if (indicatorRepository.findById(indId) == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "指标不存在: " + indId);
        }
        LocalDateTime now = LocalDateTime.now();
        String user = normalizedOperator(operator);
        PortfolioIndicatorRepository.PortfolioIndicatorRow existing =
                repository.findPortfolioIndicator(portfolioId, indId);
        PortfolioIndicatorRepository.PortfolioIndicatorRow row =
                new PortfolioIndicatorRepository.PortfolioIndicatorRow(
                        portfolioId,
                        indId,
                        isBlank(request.portfolioLevel()) ? DEFAULT_LEVEL : request.portfolioLevel().trim(),
                        MonitoringTimes.parseDateTime(request.startDate()),
                        MonitoringTimes.parseDateTime(request.endDate()),
                        existing == null ? user : existing.createUser(),
                        existing == null ? null : existing.createDept(),
                        existing == null ? now : existing.createTime(),
                        user,
                        now,
                        request.capitalSource(),
                        request.inputType());
        if (existing == null) {
            repository.insertPortfolioIndicator(row);
        } else {
            repository.updatePortfolioIndicator(row);
        }
        eventPublisher.publishRuleChanged(existing == null ? "CREATE" : "UPDATE", user, INDICATOR_TABLES);
        return toView(row);
    }

    public List<Map<String, Object>> listPackages(String keyword) {
        List<Map<String, Object>> items = new ArrayList<>();
        for (PortfolioIndicatorRepository.PackageRow row : repository.findPackages(keyword)) {
            items.add(toPackageView(row));
        }
        return List.copyOf(items);
    }

    @Transactional
    public Map<String, Object> savePackage(PackageRequest request, String operator) {
        if (request == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "组合包信息不能为空");
        }
        String bagId = isBlank(request.ptlBagId())
                ? "BAG" + UUID.randomUUID().toString().replace("-", "").substring(0, 29)
                : request.ptlBagId().trim();
        String bagName = requireText(request.ptlBagName(), "组合包名称不能为空");
        LocalDateTime now = LocalDateTime.now();
        String user = normalizedOperator(operator);
        PortfolioIndicatorRepository.PackageRow existing = repository.findPackage(bagId);
        PortfolioIndicatorRepository.PackageRow row = new PortfolioIndicatorRepository.PackageRow(
                bagId,
                bagName,
                existing == null ? user : existing.createUser(),
                existing == null ? null : existing.createDept(),
                existing == null ? now : existing.createTime(),
                user,
                now);
        if (existing == null) {
            repository.insertPackage(row);
        } else {
            repository.updatePackage(row);
        }
        repository.deletePackageDetails(bagId);
        if (request.portfolioIds() != null) {
            for (String portfolioId : request.portfolioIds()) {
                if (portfolioId == null || portfolioId.isBlank()) {
                    continue;
                }
                repository.insertPackageDetail(new PortfolioIndicatorRepository.PackageDtlRow(
                        bagId, portfolioId.trim(), user, null, now, user, now,
                        request.inputType()));
            }
        }
        eventPublisher.publishRuleChanged(existing == null ? "CREATE" : "UPDATE", user, PACKAGE_TABLES);
        return toPackageView(row);
    }

    public Map<String, Object> toView(PortfolioIndicatorRepository.PortfolioIndicatorRow row) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("portfolioId", row.portfolioId());
        map.put("indId", row.indId());
        map.put("portfolioLevel", row.portfolioLevel());
        map.put("startDate", row.startDate() == null ? null : row.startDate().toString());
        map.put("endDate", row.endDate() == null ? null : row.endDate().toString());
        map.put("capitalSource", row.capitalSource());
        map.put("inputType", row.inputType());
        map.put("createUser", row.createUser());
        map.put("createDept", row.createDept());
        map.put("createTime", row.createTime() == null ? null : row.createTime().toString());
        map.put("updateUser", row.updateUser());
        map.put("updateTime", row.updateTime() == null ? null : row.updateTime().toString());
        return map;
    }

    private Map<String, Object> toPackageView(PortfolioIndicatorRepository.PackageRow row) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("ptlBagId", row.ptlBagId());
        map.put("ptlBagName", row.ptlBagName());
        map.put("createUser", row.createUser());
        map.put("createDept", row.createDept());
        map.put("createTime", row.createTime() == null ? null : row.createTime().toString());
        map.put("updateUser", row.updateUser());
        map.put("updateTime", row.updateTime() == null ? null : row.updateTime().toString());
        List<Map<String, Object>> details = new ArrayList<>();
        for (PortfolioIndicatorRepository.PackageDtlRow dtl : repository.findPackageDetails(row.ptlBagId())) {
            Map<String, Object> detail = new LinkedHashMap<>();
            detail.put("ptlBagId", dtl.ptlBagId());
            detail.put("portfolioId", dtl.portfolioId());
            detail.put("inputType", dtl.inputType());
            details.add(detail);
        }
        map.put("details", details);
        map.put("portfolioIds", details.stream().map(d -> d.get("portfolioId")).toList());
        return map;
    }

    private static String requireText(String value, String message) {
        if (isBlank(value)) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, message);
        }
        return value.trim();
    }

    private static String normalizedOperator(String operator) {
        return isBlank(operator) ? "system" : operator.trim();
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    public record PortfolioIndicatorRequest(
            String portfolioId,
            String indId,
            String portfolioLevel,
            String startDate,
            String endDate,
            String capitalSource,
            String inputType) {
    }

    public record PackageRequest(
            String ptlBagId,
            String ptlBagName,
            List<String> portfolioIds,
            String inputType) {
    }
}
