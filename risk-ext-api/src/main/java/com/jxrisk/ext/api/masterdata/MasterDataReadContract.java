package com.jxrisk.ext.api.masterdata;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

/**
 * Public read-only contract published by the {@code masterdata} slice.
 * Downstream slices (monitoring, performance, stress-test, integration, ...)
 * must consume master data through this contract instead of touching
 * {@code features.masterdata} repositories or database entities directly.
 * All returned DTOs are immutable records.
 */
public interface MasterDataReadContract {

    /**
     * Finds portfolio summaries by portfolio IDs as of the given business date.
     */
    List<PortfolioSummary> findPortfoliosByIds(Collection<String> portIds, LocalDate bizDate);

    /**
     * Finds asset/security summaries by security IDs as of the given business date.
     */
    List<AssetSummary> findAssetsByIds(Collection<String> secIds, LocalDate bizDate);

    /**
     * Returns classification tree nodes under the optional root code.
     * A {@code null} or blank {@code rootCode} returns the top-level roots.
     */
    List<ClassNodeView> getClassTree(String rootCode);

    /**
     * Finds label/indicator definitions by label IDs.
     */
    List<LabelView> findLabelsByIds(Collection<String> labelIds);

    /**
     * Finds benchmark scheme summaries by scheme IDs.
     */
    List<BenchmarkSummary> findBenchmarksByCodes(Collection<String> schemeIds);

    /**
     * Finds portfolio summaries matching the given criteria. The default implementation is
     * backwards compatible and returns an empty list for implementations without support.
     */
    default List<PortfolioSummary> findPortfoliosByCriteria(PortfolioQueryCriteria criteria) {
        return List.of();
    }
}
