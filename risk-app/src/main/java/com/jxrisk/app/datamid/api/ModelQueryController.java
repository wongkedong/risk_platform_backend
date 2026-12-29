package com.jxrisk.app.datamid.api;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.jxdatamid.spi.model.ExecutionContext;
import com.jxdatamid.spi.model.TabularResult;
import com.jxrisk.app.datamid.model.CompositeModelExecutor;
import com.jxrisk.app.datamid.model.MetadataRepository;
import com.jxrisk.app.datamid.model.SqlUnitModelExecutor;
import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.ext.api.ApiResponse;
import com.jxrisk.ext.api.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * SQL unit/composite model query endpoint.
 */
@RestController
@RequestMapping("/api/v1/platform/models")
public class ModelQueryController {

    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");
    private static final long DEFAULT_MAX_ROWS = 10_000L;
    private static final long DEFAULT_TIMEOUT_MS = 30_000L;

    private final MetadataRepository metadataRepository;
    private final SqlUnitModelExecutor unitModelExecutor;
    private final CompositeModelExecutor compositeModelExecutor;

    public ModelQueryController(MetadataRepository metadataRepository,
                                SqlUnitModelExecutor unitModelExecutor,
                                CompositeModelExecutor compositeModelExecutor) {
        this.metadataRepository = metadataRepository;
        this.unitModelExecutor = unitModelExecutor;
        this.compositeModelExecutor = compositeModelExecutor;
    }

    @PostMapping("/{modelCode}/query")
    public ApiResponse<TabularResult> query(@PathVariable("modelCode") String modelCode,
                                            @RequestBody(required = false) ModelQueryRequest body,
                                            HttpServletRequest request) {
        ModelQueryRequest req = body == null ? ModelQueryRequest.empty() : body;
        String traceId = headerOrDefault(request, "X-Trace-Id", UUID.randomUUID().toString().replace("-", ""));
        LocalDate bizDate = req.bizDate() != null ? req.bizDate() : LocalDate.now(SHANGHAI);
        String operatorId = headerOrDefault(request, "X-Operator-Id", "system");

        ExecutionContext context = ExecutionContext.builder()
                .executionId(UUID.randomUUID().toString())
                .traceId(traceId)
                .tenantId(req.tenantId() == null || req.tenantId().isBlank() ? "default" : req.tenantId())
                .bizDate(bizDate)
                .batchNo(req.batchNo())
                .operatorId(operatorId)
                .params(req.params() == null ? Map.of() : req.params())
                .sqlParams(req.sqlParams() == null ? Map.of() : req.sqlParams())
                .maxRows(req.maxRows() != null && req.maxRows() > 0 ? req.maxRows() : DEFAULT_MAX_ROWS)
                .queryTimeoutMs(req.queryTimeoutMs() != null && req.queryTimeoutMs() > 0
                        ? req.queryTimeoutMs() : DEFAULT_TIMEOUT_MS)
                .forced(Boolean.TRUE.equals(req.forced()))
                .build();

        int offset = req.offset() != null && req.offset() >= 0 ? req.offset() : 0;
        int pageSize = req.pageSize() != null && req.pageSize() > 0 ? req.pageSize() : 0;
        List<String> selectedFields = req.selectedFields() == null ? List.of() : req.selectedFields();

        TabularResult result;
        if (metadataRepository.findSingleModel(modelCode).isPresent()) {
            result = unitModelExecutor.execute(modelCode, context, selectedFields, offset, pageSize);
        } else if (metadataRepository.findCompositeModel(modelCode).isPresent()) {
            result = compositeModelExecutor.execute(modelCode, context, selectedFields, offset, pageSize);
        } else {
            throw new PlatformException(ErrorCode.MODEL_NOT_FOUND, "模型不存在: " + modelCode);
        }
        return ApiResponse.ok(result, traceId, request.getRequestURI());
    }

    private static String headerOrDefault(HttpServletRequest request, String header, String defaultValue) {
        String value = request.getHeader(header);
        return value == null || value.isBlank() ? defaultValue : value;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ModelQueryRequest(
            Map<String, Object> params,
            Map<String, Object> sqlParams,
            LocalDate bizDate,
            String batchNo,
            String tenantId,
            List<String> selectedFields,
            Long maxRows,
            Long queryTimeoutMs,
            Integer offset,
            Integer pageSize,
            Boolean forced) {

        public static ModelQueryRequest empty() {
            return new ModelQueryRequest(null, null, null, null, null, null, null, null, null, null, null);
        }
    }
}
