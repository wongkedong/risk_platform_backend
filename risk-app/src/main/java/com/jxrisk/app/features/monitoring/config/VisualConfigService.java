package com.jxrisk.app.features.monitoring.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Visual configuration facade. Per the SCC2 DAG it must only call
 * {@link IndicatorParamService} commands and never write the parameter repository directly.
 */
@Service
@ConditionalOnProperty(name = "features.monitoring.enabled", havingValue = "true", matchIfMissing = true)
public class VisualConfigService {

    private final IndicatorParamService indicatorParamService;

    public VisualConfigService(IndicatorParamService indicatorParamService) {
        this.indicatorParamService = indicatorParamService;
    }

    public List<IndicatorParamService.ParamView> getVisualConfig(String paraCode) {
        return indicatorParamService.listParams(paraCode);
    }

    @Transactional
    public IndicatorParamService.ParamView saveVisualConfig(VisualConfigRequest request, String operator) {
        IndicatorParamService.IndicatorParamRequest paramRequest =
                new IndicatorParamService.IndicatorParamRequest(
                        request.paraCode(),
                        request.paraName(),
                        request.isForbid(),
                        request.forbidEnum(),
                        request.modelCode(),
                        request.modelValue(),
                        request.isUpRedis(),
                        request.paramDataType(),
                        request.details(),
                        request.fixRecords());
        return indicatorParamService.upsertParam(paramRequest, operator);
    }

    @Transactional
    public IndicatorParamService.ParamView saveVisualDetail(String paraCode, String granularity,
                                                           String displayType, String content,
                                                           String operator) {
        return indicatorParamService.upsertParamDetail(paraCode, granularity, displayType, content, operator);
    }

    public record VisualConfigRequest(
            String paraCode,
            String paraName,
            String isForbid,
            String forbidEnum,
            String modelCode,
            String modelValue,
            String isUpRedis,
            String paramDataType,
            List<IndicatorParamService.DetailRequest> details,
            List<IndicatorParamService.FixRecordRequest> fixRecords) {
    }
}
