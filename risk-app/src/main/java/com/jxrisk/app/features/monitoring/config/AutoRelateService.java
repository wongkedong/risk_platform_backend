package com.jxrisk.app.features.monitoring.config;

import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.ext.api.ErrorCode;
import com.jxrisk.ext.api.masterdata.MasterDataReadContract;
import com.jxrisk.ext.api.masterdata.PortfolioQueryCriteria;
import com.jxrisk.ext.api.masterdata.PortfolioSummary;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Auto-relation execution service. Reads master data only through the public
 * {@link MasterDataReadContract} and binds portfolios through
 * {@link PortfolioIndicatorService} commands.
 */
@Service
@ConditionalOnProperty(name = "features.monitoring.enabled", havingValue = "true", matchIfMissing = true)
public class AutoRelateService {

    private final AutoRelateRuleRepository ruleRepository;
    private final IndicatorRepository indicatorRepository;
    private final PortfolioIndicatorService portfolioIndicatorService;
    private final MasterDataReadContract masterDataReadContract;

    public AutoRelateService(AutoRelateRuleRepository ruleRepository,
                             IndicatorRepository indicatorRepository,
                             PortfolioIndicatorService portfolioIndicatorService,
                             MasterDataReadContract masterDataReadContract) {
        this.ruleRepository = ruleRepository;
        this.indicatorRepository = indicatorRepository;
        this.portfolioIndicatorService = portfolioIndicatorService;
        this.masterDataReadContract = masterDataReadContract;
    }

    @Transactional
    public Map<String, Object> execute(AutoRelateRequest request, String operator) {
        if (request == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "自动关联请求不能为空");
        }
        String indId = request.indId();
        if (indId == null || indId.isBlank()) {
            if (request.ruleId() == null || request.ruleId().isBlank()) {
                throw new PlatformException(ErrorCode.INVALID_PARAMETER, "指标编号不能为空");
            }
            List<String> ruleIndicators = ruleRepository.findRuleIndicators(request.ruleId().trim());
            if (ruleIndicators.isEmpty()) {
                throw new PlatformException(ErrorCode.INVALID_PARAMETER, "规则未关联指标: " + request.ruleId());
            }
            indId = ruleIndicators.get(0);
        }
        final String effectiveIndId = indId.trim();
        if (indicatorRepository.findById(effectiveIndId) == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "指标不存在: " + effectiveIndId);
        }
        if (request.ruleId() != null && !request.ruleId().isBlank()) {
            AutoRelateRuleRepository.RuleRow rule = ruleRepository.findRule(request.ruleId().trim());
            if (rule == null) {
                throw new PlatformException(ErrorCode.INVALID_PARAMETER, "规则不存在: " + request.ruleId());
            }
            ruleRepository.findRulePoolConfigs(rule.ruleId());
        }

        LocalDate bizDate = MonitoringTimes.parseDate(request.bizDate());
        if (bizDate == null) {
            bizDate = LocalDate.now();
        }
        PortfolioQueryCriteria criteria = new PortfolioQueryCriteria(
                request.keyword(),
                request.portId(),
                request.portType(),
                request.riskLevel(),
                request.managerName(),
                request.agency(),
                request.portfolioIds() == null ? List.of() : request.portfolioIds(),
                MonitoringTimes.parseDate(request.startDate()),
                MonitoringTimes.parseDate(request.endDate()),
                bizDate);
        List<PortfolioSummary> matched = masterDataReadContract.findPortfoliosByCriteria(criteria);
        List<String> boundPortfolioIds = new ArrayList<>();
        String level = request.portfolioLevel() == null || request.portfolioLevel().isBlank()
                ? "单组合" : request.portfolioLevel();
        for (PortfolioSummary summary : matched) {
            if (summary == null || summary.portId() == null || summary.portId().isBlank()) {
                continue;
            }
            portfolioIndicatorService.bindPortfolioIndicator(
                    new PortfolioIndicatorService.PortfolioIndicatorRequest(
                            summary.portId(), effectiveIndId, level,
                            request.startDate(), request.endDate(),
                            request.capitalSource(), request.inputType()),
                    operator);
            boundPortfolioIds.add(summary.portId());
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("indId", effectiveIndId);
        result.put("ruleId", request.ruleId());
        result.put("matchedCount", matched.size());
        result.put("boundCount", boundPortfolioIds.size());
        result.put("portfolioIds", boundPortfolioIds);
        return result;
    }

    public record AutoRelateRequest(
            String ruleId,
            String indId,
            String portfolioLevel,
            String keyword,
            String portId,
            String portType,
            String riskLevel,
            String managerName,
            String agency,
            List<String> portfolioIds,
            String startDate,
            String endDate,
            String bizDate,
            String capitalSource,
            String inputType) {
    }
}
