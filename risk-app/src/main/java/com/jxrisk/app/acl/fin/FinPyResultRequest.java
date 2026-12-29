package com.jxrisk.app.acl.fin;

import java.util.Map;

/**
 * Unified request model for the legacy {@code getPyResult} protocol.
 */
public record FinPyResultRequest(
        String resource,
        Map<String, Object> paramMaps,
        Map<String, Object> param,
        String apiCallType,
        Integer startrow,
        Integer rownum,
        Map<String, Object> rawFlags,
        String fileType,
        String exportName) {

    public FinPyResultRequest {
        paramMaps = paramMaps == null ? Map.of() : paramMaps;
        param = param == null ? Map.of() : param;
        rawFlags = rawFlags == null ? Map.of() : rawFlags;
    }
}
