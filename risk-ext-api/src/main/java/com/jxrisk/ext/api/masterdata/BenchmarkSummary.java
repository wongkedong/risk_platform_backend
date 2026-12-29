package com.jxrisk.ext.api.masterdata;

import java.time.LocalDate;

/**
 * Immutable read model of a benchmark scheme.
 */
public record BenchmarkSummary(
        String schemeId,
        String schemeName,
        String classCode,
        LocalDate effectiveDate,
        boolean effective) {
}
