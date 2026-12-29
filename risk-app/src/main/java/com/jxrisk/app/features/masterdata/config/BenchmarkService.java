package com.jxrisk.app.features.masterdata.config;

import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.app.platform.event.DomainEventPublisher;
import com.jxrisk.ext.api.DomainEvent;
import com.jxrisk.ext.api.ErrorCode;
import com.jxrisk.ext.api.masterdata.BenchmarkSummary;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Base-configuration service (benchmark schemes, effective dates, benchmark configs,
 * card groups and ClickHouse benchmark/market master data). Every write publishes
 * {@code MASTERDATA_BENCHMARK_CHANGED} so the L1 cache is invalidated after commit.
 */
@Service
public class BenchmarkService {

    public static final String EVENT_BENCHMARK_CHANGED = "MASTERDATA_BENCHMARK_CHANGED";

    private static final String TENANT_ID = "default";
    private static final List<String> SCHEME_TABLES = List.of(
            "benchmark_scheme", "benchmark_effective_date", "benchmark_config");
    private static final List<String> CONFIG_TABLES = List.of(
            "benchmark_effective_date", "benchmark_config");
    private static final List<String> CARD_TABLES = List.of("tm_card_grp", "tm_card");
    private static final List<String> BENCHMARK_TABLES = List.of("dwd_mkt_benchmark");
    private static final List<String> BENCHMARK_DET_TABLES = List.of("dwd_mkt_benchmark_det");
    private static final List<String> BENCHMARK_QUOTE_TABLES = List.of("dwd_mkt_benchmark_quote");
    private static final List<String> INDEX_TABLES = List.of("dwd_mkt_index", "dwd_mkt_index_member");
    private static final List<String> INDEX_QUOTE_TABLES = List.of("dwd_mkt_index_quote");
    private static final List<String> RATE_TABLES = List.of("dwd_mkt_rate");
    private static final List<String> RISK_FREE_TABLES = List.of("dwd_ast_risk_free_rate");
    private static final List<String> INVEST_POOL_TABLES = List.of("dwd_invest_pool_list");
    private static final List<String> PTL_GROUP_TABLES = List.of("dwd_ptl_group", "dwd_ptl_group_fund");

    private final BenchmarkRepository benchmarkRepository;
    private final CardConfigRepository cardConfigRepository;
    private final DomainEventPublisher domainEventPublisher;

    public BenchmarkService(BenchmarkRepository benchmarkRepository,
                            CardConfigRepository cardConfigRepository,
                            DomainEventPublisher domainEventPublisher) {
        this.benchmarkRepository = benchmarkRepository;
        this.cardConfigRepository = cardConfigRepository;
        this.domainEventPublisher = domainEventPublisher;
    }

    // ------------------------------------------------------------------ schemes

    public List<SchemeView> listSchemes(String keyword) {
        List<BenchmarkRepository.SchemeRow> rows = benchmarkRepository.findSchemes(keyword);
        List<SchemeView> views = new ArrayList<>(rows.size());
        for (BenchmarkRepository.SchemeRow row : rows) {
            views.add(toView(row));
        }
        return List.copyOf(views);
    }

    public SchemeView getScheme(String seqno) {
        return toView(requireScheme(seqno));
    }

    @Transactional
    public SchemeView createScheme(SchemeRequest request, String operator) {
        if (request == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "基准方案不能为空");
        }
        String seqno = request.seqno() == null || request.seqno().isBlank()
                ? "SCH" + UUID.randomUUID().toString().replace("-", "").substring(0, 29)
                : request.seqno().trim();
        if (seqno.length() > 64) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "基准方案编号长度不能超过 64");
        }
        if (benchmarkRepository.findScheme(seqno) != null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "基准方案已存在: " + seqno);
        }
        LocalDate effectiveDate = request.effectiveDate() == null ? LocalDate.now() : request.effectiveDate();
        LocalDateTime now = LocalDateTime.now();
        BenchmarkRepository.SchemeRow row = new BenchmarkRepository.SchemeRow(
                seqno, request.schemeName(), request.classCode(), effectiveDate,
                request.effectFlag() == null || request.effectFlag(), operator, now, operator, now);
        benchmarkRepository.insertScheme(row, operator);
        publishBenchmarkChanged(operator, "SCHEME_CREATE", effectiveDate, SCHEME_TABLES);
        return new SchemeView(row.seqno(), row.schemeName(), row.classCode(), row.effectiveDate(),
                row.effectFlag(), row.createUser(), row.createTime(), row.updateUser(), row.updateTime());
    }

    @Transactional
    public SchemeView updateScheme(String seqno, SchemeRequest request, String operator) {
        BenchmarkRepository.SchemeRow existing = requireScheme(seqno);
        SchemeRequest update = request == null ? new SchemeRequest(null, null, null, null, null) : request;
        BenchmarkRepository.SchemeRow merged = new BenchmarkRepository.SchemeRow(
                existing.seqno(),
                update.schemeName() != null ? update.schemeName() : existing.schemeName(),
                update.classCode() != null ? update.classCode() : existing.classCode(),
                update.effectiveDate() != null ? update.effectiveDate() : existing.effectiveDate(),
                update.effectFlag() != null ? update.effectFlag() : existing.effectFlag(),
                existing.createUser(), existing.createTime(), operator, LocalDateTime.now());
        benchmarkRepository.updateScheme(merged, operator);
        publishBenchmarkChanged(operator, "SCHEME_UPDATE", merged.effectiveDate(), SCHEME_TABLES);
        return toView(merged);
    }

    public List<BenchmarkSummary> findBenchmarkSummaries(Collection<String> schemeIds) {
        List<BenchmarkRepository.SchemeRow> rows = benchmarkRepository.findSchemesBySeqnos(schemeIds);
        List<BenchmarkSummary> summaries = new ArrayList<>(rows.size());
        for (BenchmarkRepository.SchemeRow row : rows) {
            summaries.add(new BenchmarkSummary(
                    row.seqno(),
                    row.schemeName(),
                    row.classCode(),
                    row.effectiveDate(),
                    Boolean.TRUE.equals(row.effectFlag())));
        }
        return List.copyOf(summaries);
    }

    // ------------------------------------------------------------------ effective dates & configs

    public List<BenchmarkRepository.EffectiveDateRow> listEffectiveDates(String schemeSeqno) {
        return benchmarkRepository.findEffectiveDates(schemeSeqno);
    }

    @Transactional
    public BenchmarkRepository.EffectiveDateRow createEffectiveDate(String schemeSeqno,
                                                                      EffectiveDateRequest request,
                                                                      String operator) {
        requireScheme(schemeSeqno);
        if (request == null || request.effectiveDate() == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "生效日期不能为空");
        }
        String seqno = request.seqno() == null || request.seqno().isBlank()
                ? "ED" + UUID.randomUUID().toString().replace("-", "").substring(0, 30)
                : request.seqno().trim();
        LocalDateTime now = LocalDateTime.now();
        BenchmarkRepository.EffectiveDateRow row = new BenchmarkRepository.EffectiveDateRow(
                seqno, schemeSeqno, request.effectiveDate(), Boolean.TRUE.equals(request.initial()),
                operator, now, operator, now);
        benchmarkRepository.insertEffectiveDate(row, operator);
        publishBenchmarkChanged(operator, "EFFECTIVE_DATE_CREATE", row.effectiveDate(), CONFIG_TABLES);
        return row;
    }

    public List<BenchmarkRepository.BenchmarkConfigRow> listBenchmarkConfigs(String effectiveDateSeqno) {
        return benchmarkRepository.findBenchmarkConfigs(effectiveDateSeqno);
    }

    @Transactional
    public BenchmarkRepository.BenchmarkConfigRow createBenchmarkConfig(BenchmarkConfigRequest request,
                                                                         String operator) {
        if (request == null || request.effectiveDateSeqno() == null || request.effectiveDateSeqno().isBlank()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "生效日期序号不能为空");
        }
        String seqno = request.seqno() == null || request.seqno().isBlank()
                ? "BC" + UUID.randomUUID().toString().replace("-", "").substring(0, 30)
                : request.seqno().trim();
        LocalDateTime now = LocalDateTime.now();
        BenchmarkRepository.BenchmarkConfigRow row = new BenchmarkRepository.BenchmarkConfigRow(
                seqno, request.effectiveDateSeqno(), request.classCode(), request.parentClassCode(),
                request.weight(), request.benchmarkType(), request.benchmarkId(),
                request.benchmarkValue(), request.termPoint(), request.bp(),
                Boolean.TRUE.equals(request.edited()), operator, now, operator, now);
        benchmarkRepository.insertBenchmarkConfig(row, operator);
        publishBenchmarkChanged(operator, "BENCHMARK_CONFIG_CREATE", LocalDate.now(), CONFIG_TABLES);
        return row;
    }

    @Transactional
    public BenchmarkRepository.BenchmarkConfigRow updateBenchmarkConfig(String seqno,
                                                                         BenchmarkConfigRequest request,
                                                                         String operator) {
        BenchmarkRepository.BenchmarkConfigRow existing = findBenchmarkConfig(seqno);
        BenchmarkConfigRequest update = request == null
                ? new BenchmarkConfigRequest(null, null, null, null, null, null, null, null, null, null, null)
                : request;
        BenchmarkRepository.BenchmarkConfigRow merged = new BenchmarkRepository.BenchmarkConfigRow(
                existing.seqno(),
                update.effectiveDateSeqno() != null ? update.effectiveDateSeqno() : existing.effectiveDateSeqno(),
                update.classCode() != null ? update.classCode() : existing.classCode(),
                update.parentClassCode() != null ? update.parentClassCode() : existing.parentClassCode(),
                update.weight() != null ? update.weight() : existing.weight(),
                update.benchmarkType() != null ? update.benchmarkType() : existing.benchmarkType(),
                update.benchmarkId() != null ? update.benchmarkId() : existing.benchmarkId(),
                update.benchmarkValue() != null ? update.benchmarkValue() : existing.benchmarkValue(),
                update.termPoint() != null ? update.termPoint() : existing.termPoint(),
                update.bp() != null ? update.bp() : existing.bp(),
                update.edited() != null ? update.edited() : existing.edited(),
                existing.createUser(), existing.createTime(), operator, LocalDateTime.now());
        benchmarkRepository.updateBenchmarkConfig(merged, operator);
        publishBenchmarkChanged(operator, "BENCHMARK_CONFIG_UPDATE", LocalDate.now(), CONFIG_TABLES);
        return merged;
    }

    private BenchmarkRepository.BenchmarkConfigRow findBenchmarkConfig(String seqno) {
        BenchmarkRepository.BenchmarkConfigRow row = benchmarkRepository.findBenchmarkConfigBySeqno(seqno);
        if (row == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "基准配置不存在: " + seqno);
        }
        return row;
    }

    // ------------------------------------------------------------------ card groups (tm_card_grp.GRD_ID)

    public List<CardConfigRepository.CardGroupRow> listCardGroups(String grdType) {
        return cardConfigRepository.listCardGroups(grdType);
    }

    @Transactional
    public CardConfigRepository.CardGroupRow createCardGroup(CardGroupRequest request, String operator) {
        if (request == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "卡片分组不能为空");
        }
        String grdId = request.grdId() == null || request.grdId().isBlank()
                ? "GRD" + UUID.randomUUID().toString().replace("-", "").substring(0, 29)
                : request.grdId().trim();
        if (cardConfigRepository.findCardGroup(grdId) != null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "卡片分组已存在: " + grdId);
        }
        CardConfigRepository.CardGroupRow row = new CardConfigRepository.CardGroupRow(
                grdId, request.grpName(), request.fjjdId(), request.fjjdName(),
                request.effcFlg(), request.grdType(), operator, operator, null, null);
        cardConfigRepository.insertCardGroup(row, operator);
        publishBenchmarkChanged(operator, "CARD_GROUP_CREATE", LocalDate.now(), CARD_TABLES);
        return row;
    }

    @Transactional
    public CardConfigRepository.CardGroupRow updateCardGroup(String grdId,
                                                              CardGroupRequest request,
                                                              String operator) {
        CardConfigRepository.CardGroupRow existing = cardConfigRepository.findCardGroup(grdId);
        if (existing == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "卡片分组不存在: " + grdId);
        }
        CardGroupRequest update = request == null ? new CardGroupRequest(null, null, null, null, null, null)
                : request;
        CardConfigRepository.CardGroupRow merged = new CardConfigRepository.CardGroupRow(
                existing.grdId(),
                update.grpName() != null ? update.grpName() : existing.grpName(),
                update.fjjdId() != null ? update.fjjdId() : existing.fjjdId(),
                update.fjjdName() != null ? update.fjjdName() : existing.fjjdName(),
                update.effcFlg() != null ? update.effcFlg() : existing.effcFlg(),
                update.grdType() != null ? update.grdType() : existing.grdType(),
                existing.createUser(), operator, existing.createTime(), LocalDateTime.now());
        cardConfigRepository.updateCardGroup(merged, operator);
        publishBenchmarkChanged(operator, "CARD_GROUP_UPDATE", LocalDate.now(), CARD_TABLES);
        return merged;
    }

    // ------------------------------------------------------------------ ClickHouse benchmark/index/rate

    public List<BenchmarkRepository.BenchmarkRow> listBenchmarks() {
        return benchmarkRepository.findBenchmarks();
    }

    @Transactional
    public BenchmarkRepository.BenchmarkRow saveBenchmark(BenchmarkRepository.BenchmarkRow row, String operator) {
        benchmarkRepository.upsertBenchmark(row, operator);
        publishBenchmarkChanged(operator, "BENCHMARK_UPSERT", LocalDate.now(), BENCHMARK_TABLES);
        return row;
    }

    @Transactional
    public BenchmarkRepository.BenchmarkDetRow saveBenchmarkDet(BenchmarkRepository.BenchmarkDetRow row,
                                                                String operator) {
        benchmarkRepository.upsertBenchmarkDet(row, operator);
        publishBenchmarkChanged(operator, "BENCHMARK_DET_UPSERT", row.validDate(), BENCHMARK_DET_TABLES);
        return row;
    }

    @Transactional
    public BenchmarkRepository.BenchmarkQuoteRow saveBenchmarkQuote(BenchmarkRepository.BenchmarkQuoteRow row,
                                                                    String operator) {
        benchmarkRepository.upsertBenchmarkQuote(row, operator);
        publishBenchmarkChanged(operator, "BENCHMARK_QUOTE_UPSERT", row.validDate(), BENCHMARK_QUOTE_TABLES);
        return row;
    }

    public List<BenchmarkRepository.IndexRow> listIndices() {
        return benchmarkRepository.findIndices();
    }

    @Transactional
    public BenchmarkRepository.IndexRow saveIndex(BenchmarkRepository.IndexRow row, String operator) {
        benchmarkRepository.upsertIndex(row, operator);
        publishBenchmarkChanged(operator, "INDEX_UPSERT", LocalDate.now(), INDEX_TABLES);
        return row;
    }

    @Transactional
    public BenchmarkRepository.IndexMemberRow saveIndexMember(BenchmarkRepository.IndexMemberRow row,
                                                              String operator) {
        benchmarkRepository.upsertIndexMember(row, operator);
        publishBenchmarkChanged(operator, "INDEX_MEMBER_UPSERT", row.validDate(), INDEX_TABLES);
        return row;
    }

    @Transactional
    public BenchmarkRepository.IndexQuoteRow saveIndexQuote(BenchmarkRepository.IndexQuoteRow row,
                                                            String operator) {
        benchmarkRepository.upsertIndexQuote(row, operator);
        publishBenchmarkChanged(operator, "INDEX_QUOTE_UPSERT", row.validDate(), INDEX_QUOTE_TABLES);
        return row;
    }

    public List<BenchmarkRepository.RateRow> listRates() {
        return benchmarkRepository.findRates();
    }

    @Transactional
    public BenchmarkRepository.RateRow saveRate(BenchmarkRepository.RateRow row) {
        benchmarkRepository.upsertRate(row);
        publishBenchmarkChanged("SYSTEM", "RATE_UPSERT", LocalDate.now(), RATE_TABLES);
        return row;
    }

    public List<BenchmarkRepository.RiskFreeRateRow> listRiskFreeRates() {
        return benchmarkRepository.findRiskFreeRates();
    }

    public BenchmarkRepository.RiskFreeRateRow getRiskFreeRate(String secNq) {
        return benchmarkRepository.findRiskFreeRate(secNq);
    }

    @Transactional
    public BenchmarkRepository.RiskFreeRateRow saveRiskFreeRate(BenchmarkRepository.RiskFreeRateRow row,
                                                                String operator) {
        benchmarkRepository.upsertRiskFreeRate(row, operator);
        publishBenchmarkChanged(operator, "RISK_FREE_RATE_UPSERT", LocalDate.now(), RISK_FREE_TABLES);
        return row;
    }

    public List<BenchmarkRepository.InvestPoolRow> listInvestPool(String groupId, LocalDate validDate) {
        return benchmarkRepository.findInvestPool(groupId, validDate);
    }

    @Transactional
    public BenchmarkRepository.InvestPoolRow saveInvestPool(BenchmarkRepository.InvestPoolRow row, String operator) {
        benchmarkRepository.upsertInvestPool(row, operator);
        publishBenchmarkChanged(operator, "INVEST_POOL_UPSERT", row.validDate(), INVEST_POOL_TABLES);
        return row;
    }

    public List<BenchmarkRepository.PtlGroupRow> listPtlGroups() {
        return benchmarkRepository.findPtlGroups();
    }

    @Transactional
    public BenchmarkRepository.PtlGroupRow savePtlGroup(BenchmarkRepository.PtlGroupRow row, String operator) {
        benchmarkRepository.upsertPtlGroup(row, operator);
        publishBenchmarkChanged(operator, "PTL_GROUP_UPSERT", row.validDate(), PTL_GROUP_TABLES);
        return row;
    }

    public List<BenchmarkRepository.PtlGroupFundRow> listPtlGroupFunds(String groupId) {
        return benchmarkRepository.findPtlGroupFunds(groupId);
    }

    @Transactional
    public BenchmarkRepository.PtlGroupFundRow savePtlGroupFund(BenchmarkRepository.PtlGroupFundRow row,
                                                                String operator) {
        benchmarkRepository.upsertPtlGroupFund(row, operator);
        publishBenchmarkChanged(operator, "PTL_GROUP_FUND_UPSERT", row.validDate(), PTL_GROUP_TABLES);
        return row;
    }

    // ------------------------------------------------------------------ helpers

    private BenchmarkRepository.SchemeRow requireScheme(String seqno) {
        BenchmarkRepository.SchemeRow row = benchmarkRepository.findScheme(seqno);
        if (row == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "基准方案不存在: " + seqno);
        }
        return row;
    }

    private void publishBenchmarkChanged(String operator, String operation,
                                         LocalDate bizDate, List<String> tables) {
        String date = (bizDate == null ? LocalDate.now() : bizDate).toString();
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("operation", operation);
        payload.put("operatorId", operator);
        payload.put("affectedResources", tables);
        payload.put("affectedBizDates", List.of(date));
        domainEventPublisher.publishAfterCommit(new DomainEvent(
                UUID.randomUUID().toString().replace("-", ""),
                EVENT_BENCHMARK_CHANGED,
                "MASTERDATA",
                DomainEvent.STATE_SUCCEEDED,
                TENANT_ID,
                date,
                tables,
                tables,
                tables,
                Instant.now(),
                payload));
    }

    private static SchemeView toView(BenchmarkRepository.SchemeRow row) {
        return new SchemeView(row.seqno(), row.schemeName(), row.classCode(), row.effectiveDate(),
                row.effectFlag(), row.createUser(), row.createTime(), row.updateUser(), row.updateTime());
    }

    public record SchemeRequest(String seqno,
                                String schemeName,
                                String classCode,
                                LocalDate effectiveDate,
                                Boolean effectFlag) {
    }

    public record SchemeView(String seqno,
                             String schemeName,
                             String classCode,
                             LocalDate effectiveDate,
                             Boolean effectFlag,
                             String createUser,
                             LocalDateTime createTime,
                             String updateUser,
                             LocalDateTime updateTime) {
    }

    public record EffectiveDateRequest(String seqno, LocalDate effectiveDate, Boolean initial) {
    }

    public record BenchmarkConfigRequest(String seqno,
                                         String effectiveDateSeqno,
                                         String classCode,
                                         String parentClassCode,
                                         BigDecimal weight,
                                         String benchmarkType,
                                         String benchmarkId,
                                         BigDecimal benchmarkValue,
                                         BigDecimal termPoint,
                                         BigDecimal bp,
                                         Boolean edited) {
    }

    public record CardGroupRequest(String grdId,
                                   String grpName,
                                   String fjjdId,
                                   String fjjdName,
                                   String effcFlg,
                                   String grdType) {
    }
}
