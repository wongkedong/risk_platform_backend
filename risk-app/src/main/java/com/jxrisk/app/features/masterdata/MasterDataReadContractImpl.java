package com.jxrisk.app.features.masterdata;

import com.jxrisk.app.features.masterdata.asset.AssetService;
import com.jxrisk.app.features.masterdata.classinfo.ClassInfoService;
import com.jxrisk.app.features.masterdata.config.BenchmarkService;
import com.jxrisk.app.features.masterdata.label.LabelRepository;
import com.jxrisk.app.features.masterdata.portfolio.PortfolioService;
import com.jxrisk.ext.api.masterdata.AssetSummary;
import com.jxrisk.ext.api.masterdata.BenchmarkSummary;
import com.jxrisk.ext.api.masterdata.ClassNodeView;
import com.jxrisk.ext.api.masterdata.LabelView;
import com.jxrisk.ext.api.masterdata.MasterDataReadContract;
import com.jxrisk.ext.api.masterdata.PortfolioQueryCriteria;
import com.jxrisk.ext.api.masterdata.PortfolioSummary;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Default implementation of {@link MasterDataReadContract}. Downstream slices consume
 * master data exclusively through this read-only contract and receive immutable DTOs.
 */
@Component
public class MasterDataReadContractImpl implements MasterDataReadContract {

    private final PortfolioService portfolioService;
    private final AssetService assetService;
    private final ClassInfoService classInfoService;
    private final LabelRepository labelRepository;
    private final BenchmarkService benchmarkService;

    public MasterDataReadContractImpl(PortfolioService portfolioService,
                                      AssetService assetService,
                                      ClassInfoService classInfoService,
                                      LabelRepository labelRepository,
                                      BenchmarkService benchmarkService) {
        this.portfolioService = portfolioService;
        this.assetService = assetService;
        this.classInfoService = classInfoService;
        this.labelRepository = labelRepository;
        this.benchmarkService = benchmarkService;
    }

    @Override
    public List<PortfolioSummary> findPortfoliosByIds(Collection<String> portIds, LocalDate bizDate) {
        if (portIds == null || portIds.isEmpty()) {
            return List.of();
        }
        return portfolioService.findSummaries(portIds, bizDate);
    }

    @Override
    public List<AssetSummary> findAssetsByIds(Collection<String> secIds, LocalDate bizDate) {
        if (secIds == null || secIds.isEmpty()) {
            return List.of();
        }
        return assetService.findSummaries(secIds, bizDate);
    }

    @Override
    public List<ClassNodeView> getClassTree(String rootCode) {
        return classInfoService.getClassTree(rootCode);
    }

    @Override
    public List<LabelView> findLabelsByIds(Collection<String> labelIds) {
        if (labelIds == null || labelIds.isEmpty()) {
            return List.of();
        }
        List<LabelRepository.LabelRow> rows = labelRepository.findByIds(labelIds);
        List<LabelView> views = new ArrayList<>(rows.size());
        for (LabelRepository.LabelRow row : rows) {
            views.add(new LabelView(
                    row.labelId(),
                    row.labelName(),
                    row.labelDesc(),
                    row.labelType(),
                    row.labelSourceTable(),
                    row.dynamic(),
                    row.sortOrder(),
                    row.dateDim()));
        }
        return List.copyOf(views);
    }

    @Override
    public List<PortfolioSummary> findPortfoliosByCriteria(PortfolioQueryCriteria criteria) {
        if (criteria == null) {
            return List.of();
        }
        return portfolioService.findSummaries(criteria);
    }

    @Override
    public List<BenchmarkSummary> findBenchmarksByCodes(Collection<String> schemeIds) {
        if (schemeIds == null || schemeIds.isEmpty()) {
            return List.of();
        }
        return benchmarkService.findBenchmarkSummaries(schemeIds);
    }
}
