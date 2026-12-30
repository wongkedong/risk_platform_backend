package com.jxrisk.app.features.stresstest.engine;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jxdatamid.plugin.dialect.clickhouse.ClickHouseCollapseWriter;
import com.jxdatamid.spi.dialect.DataSourceDialectSpi;
import com.jxrisk.app.acl.task.TaskCancellationRegistry;
import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.app.platform.config.PlatformDataSource;
import com.jxrisk.ext.api.ErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Local deterministic stress-test engine (sandbox default). Every financial calculation uses
 * {@link BigDecimal} with 6-decimal half-up rounding: rate parallel shift
 * {@code ΔP ≈ -D_mod · Δy}, credit spread widening, equity NAV drawdown and liquidity
 * redemption/coverage. Results and human-readable {@code CALC_PROC} explanations are written
 * through {@link ClickHouseCollapseWriter} into the three Phase 3D read models.
 */
@Component
@ConditionalOnProperty(name = "features.stresstest.enabled", havingValue = "true", matchIfMissing = true)
public class LocalDeterministicStressEngine implements StressExecutionEngine {

    private static final Logger log = LoggerFactory.getLogger(LocalDeterministicStressEngine.class);

    public static final String ENGINE_TYPE = "local-deterministic";

    private static final int SCALE = 6;
    private static final BigDecimal ZERO = new BigDecimal("0.000000");
    private static final BigDecimal TEN_THOUSAND = new BigDecimal("10000");
    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final BigDecimal DEFAULT_BASE_NAV = new BigDecimal("1000000.000000");
    private static final BigDecimal DEFAULT_DURATION = new BigDecimal("3.000000");
    private static final BigDecimal DEFAULT_CONVERSION_COEFF = new BigDecimal("0.900000");
    private static final BigDecimal DEFAULT_REDEMPTION_RATE = new BigDecimal("0.100000");
    private static final BigDecimal DEFAULT_P_RATIO = new BigDecimal("0.300000");
    private static final BigDecimal DEFAULT_I_RATIO = new BigDecimal("0.700000");

    public static final String TABLE_PORT_IND = "tag_st_port_ind_value";
    public static final String TABLE_ASSET_IND = "tag_st_asset_ind_value";
    public static final String TABLE_PORT_IND_EXP = "tag_st_port_ind_value_exp";

    private static final List<String> PORT_COLUMNS = List.of(
            "TEST_ID", "PORT_ID", "NET_ASSET", "LEVER_RATIO", "NEXT_OPEN_START_DATE",
            "REDEEM_RATIO_LIGHT", "REDEEM_RATIO_MIDDLE", "REDEEM_RATIO_HEAVY",
            "NV_FALL_AMT_LIGHT", "NV_FALL_AMT_MIDDLE", "NV_FALL_AMT_HEAVY",
            "NET_VALUE_FALL_LIGHT", "NET_VALUE_FALL_MIDDLE", "NET_VALUE_FALL_HEAVY",
            "PRESS_NV_LIGHT", "PRESS_NV_MIDDLE", "PRESS_NV_HEAVY",
            "FLOW_COMP_IND_LIGHT", "FLOW_COMP_IND_MIDDLE", "FLOW_COMP_IND_HEAVY",
            "AVG_REMAIN_DURAION_CTH", "P_INVESTER_PERCENT", "I_INVESTER_PERCENT",
            "INPUT_TYPE", "CREATE_USER", "CREATE_TIME", "UPDATE_USER", "UPDATE_TIME", "REMARK");

    private static final List<String> ASSET_COLUMNS = List.of(
            "TEST_ID", "PORT_ID", "SEC_ID", "CODE", "MDATE", "ST_OBJ_TYPE",
            "LIQ_COEF_TYPE", "LIQ_COEF_LIGHT", "FULL_MV", "M_DURATION", "DAY_BETA",
            "NV_FALL_AMT_LIGHT", "NV_FALL_AMT_MIDDLE", "NV_FALL_AMT_HEAVY",
            "NET_VALUE_FALL_LIGHT", "NET_VALUE_FALL_MIDDLE", "NET_VALUE_FALL_HEAVY",
            "PRESS_NV_LIGHT", "PRESS_NV_MIDDLE", "PRESS_NV_HEAVY",
            "ESTIMATE_LOSS_LIGHT", "ESTIMATE_LOSS_MIDDLE", "ESTIMATE_LOSS_HEAVY",
            "OUPON_SPECIES", "INPUT_TYPE", "CREATE_USER", "CREATE_TIME",
            "UPDATE_USER", "UPDATE_TIME", "REMARK");

    private static final List<String> EXP_COLUMNS = List.of(
            "TEST_ID", "PORT_ID", "CODE", "IND_ID", "LEVEL", "IND_VALUE", "CALC_PROC",
            "INPUT_TYPE", "CREATE_USER", "CREATE_TIME", "UPDATE_USER", "UPDATE_TIME");

    private final JdbcTemplate ckJdbc;
    private final ClickHouseCollapseWriter collapseWriter;
    private final JdbcTemplate mysqlJdbc;
    private final TaskCancellationRegistry cancellationRegistry;
    private final ObjectMapper objectMapper;
    private final long phaseDelayMs;

    public LocalDeterministicStressEngine(
            @Qualifier("clickHouseJdbcTemplate") JdbcTemplate ckJdbc,
            @Qualifier("clickHouseCollapseWriter") ClickHouseCollapseWriter collapseWriter,
            PlatformDataSource platformDataSource,
            TaskCancellationRegistry cancellationRegistry,
            ObjectMapper objectMapper,
            @Value("${features.stresstest.local-phase-delay-ms:0}") long phaseDelayMs) {
        this.ckJdbc = ckJdbc;
        this.collapseWriter = collapseWriter;
        this.mysqlJdbc = platformDataSource.jdbcTemplate();
        this.cancellationRegistry = cancellationRegistry;
        this.objectMapper = objectMapper;
        this.phaseDelayMs = Math.max(0L, phaseDelayMs);
    }

    @Override
    public String engineType() {
        return ENGINE_TYPE;
    }

    @Override
    public StressExecutionResult execute(StressExecutionRequest request) {
        try {
            ensureActive(request);
            if (phaseDelayMs > 0) {
                sleepWithCancellation(request, phaseDelayMs);
            }
            ensureActive(request);

            String scenarioType = normalizeScenarioType(stringValue(request.scenario().get("scenarioType")));
            Map<String, Object> shockParams = readShockParams(request.scenario());
            ShockSpec shock = parseShock(scenarioType, shockParams);
            LiquidityDefaults defaults = loadLiquidityDefaults();

            List<Map<String, Object>> portRows = new ArrayList<>();
            List<Map<String, Object>> assetRows = new ArrayList<>();
            List<Map<String, Object>> expRows = new ArrayList<>();
            LocalDateTime now = LocalDateTime.now();
            Timestamp auditTime = Timestamp.valueOf(now);
            Date nextOpenStartDate = Date.valueOf(request.bizDate());
            Date assetMaturityDate = Date.valueOf(request.bizDate().plusYears(3));

            BigDecimal totalPnl = ZERO;
            BigDecimal worstPnl = null;
            String worstPortId = null;
            for (String rawPortId : request.portIds()) {
                ensureActive(request);
                String portId = rawPortId == null ? null : rawPortId.trim();
                if (portId == null || portId.isEmpty()) {
                    continue;
                }
                PortfolioMetrics metrics = resolveMetrics(portId, request);
                Outcome light = computeOutcome(shock, metrics, defaults, new BigDecimal("1"));
                Outcome middle = computeOutcome(shock, metrics, defaults, new BigDecimal("2"));
                Outcome heavy = computeOutcome(shock, metrics, defaults, new BigDecimal("3"));

                portRows.add(buildPortRow(request, portId, metrics, light, middle, heavy,
                        nextOpenStartDate, auditTime));
                assetRows.add(buildAssetRow(request, portId, metrics, light, middle, heavy,
                        assetMaturityDate, auditTime));
                expRows.addAll(buildExpRows(request, portId, scenarioType, light, middle, heavy, auditTime));

                totalPnl = totalPnl.add(light.pnl());
                if (worstPnl == null || light.pnl().compareTo(worstPnl) < 0) {
                    worstPnl = light.pnl();
                    worstPortId = portId;
                }
            }
            ensureActive(request);

            if (request.progressListener() != null) {
                request.progressListener().onProgress("WRITING_RESULT", 90, "写入压测结果");
            }
            ensureActive(request);

            writeRows(TABLE_PORT_IND, List.of("TEST_ID", "PORT_ID"), PORT_COLUMNS, portRows,
                    "tag_st_port_ind_value");
            writeRows(TABLE_ASSET_IND, List.of("TEST_ID", "PORT_ID", "SEC_ID", "CODE"), ASSET_COLUMNS, assetRows,
                    "tag_st_asset_ind_value");
            writeRows(TABLE_PORT_IND_EXP, List.of("TEST_ID", "PORT_ID", "IND_ID", "CODE", "LEVEL"),
                    EXP_COLUMNS, expRows, "tag_st_port_ind_value_exp");

            Map<String, Object> summary = new LinkedHashMap<>();
            summary.put("portCount", portRows.size());
            summary.put("assetCount", assetRows.size());
            summary.put("explainCount", expRows.size());
            summary.put("totalPnl", totalPnl);
            summary.put("worstPnl", worstPnl == null ? ZERO : worstPnl);
            summary.put("worstPortId", worstPortId);
            return StressExecutionResult.success(summary);
        } catch (CancelledSignal ex) {
            log.info("Local stress engine observed cancellation taskId={}", request.taskId());
            return StressExecutionResult.cancelledResult();
        }
    }

    public PortfolioMetrics loadPortfolioMetrics(String portId, LocalDate bizDate) {
        String cleanPortId = portId == null ? "" : portId.trim();
        BigDecimal baseNav = null;
        BigDecimal duration = null;
        Date effectiveDate = Date.valueOf(bizDate == null ? LocalDate.now() : bizDate);
        try {
            List<Map<String, Object>> finRows = ckJdbc.query(
                    "SELECT PORT_ID, VALID_DATE, NAV, NET_ASSET FROM tag_ptl_fin_daily "
                            + "WHERE _sign = 1 AND PORT_ID = ? AND VALID_DATE <= ? "
                            + "ORDER BY VALID_DATE DESC LIMIT 1",
                    (rs, rowNum) -> {
                        Map<String, Object> row = new LinkedHashMap<>();
                        row.put("NET_ASSET", rs.getBigDecimal("NET_ASSET"));
                        row.put("NAV", rs.getBigDecimal("NAV"));
                        return row;
                    }, cleanPortId, effectiveDate);
            if (!finRows.isEmpty()) {
                Map<String, Object> row = finRows.get(0);
                Object netAsset = row.get("NET_ASSET");
                Object nav = row.get("NAV");
                baseNav = netAsset instanceof BigDecimal value && value.signum() != 0
                        ? value : (nav instanceof BigDecimal value ? value : null);
            }
        } catch (DataAccessException ex) {
            log.debug("Fin daily metrics unavailable for {}: {}", cleanPortId, ex.getMessage());
        }
        try {
            List<BigDecimal> durationRows = ckJdbc.query(
                    "SELECT PORT_ID, VALID_DATE, PTL_DURATION FROM tag_ptl_risk_daily "
                            + "WHERE _sign = 1 AND PORT_ID = ? AND VALID_DATE <= ? "
                            + "ORDER BY VALID_DATE DESC LIMIT 1",
                    (rs, rowNum) -> rs.getBigDecimal("PTL_DURATION"), cleanPortId, effectiveDate);
            if (!durationRows.isEmpty() && durationRows.get(0) != null) {
                duration = durationRows.get(0);
            }
        } catch (DataAccessException ex) {
            log.debug("Risk daily duration unavailable for {}: {}", cleanPortId, ex.getMessage());
        }
        return new PortfolioMetrics(
                (baseNav == null ? DEFAULT_BASE_NAV : baseNav).setScale(SCALE, RoundingMode.HALF_UP),
                (duration == null ? DEFAULT_DURATION : duration).setScale(SCALE, RoundingMode.HALF_UP));
    }

    // ------------------------------------------------------------------ calculation

    private PortfolioMetrics resolveMetrics(String portId, StressExecutionRequest request) {
        PortfolioMetrics loaded = loadPortfolioMetrics(portId, request.bizDate());
        BigDecimal baseNav = overrideDecimal(request.parameters(), "baseNav", portId);
        BigDecimal duration = overrideDecimal(request.parameters(), "modifiedDuration", portId);
        if (duration == null) {
            duration = overrideDecimal(request.parameters(), "duration", portId);
        }
        return new PortfolioMetrics(
                (baseNav == null ? loaded.baseNav() : baseNav).setScale(SCALE, RoundingMode.HALF_UP),
                (duration == null ? loaded.modifiedDuration() : duration).setScale(SCALE, RoundingMode.HALF_UP));
    }

    private Outcome computeOutcome(ShockSpec shock, PortfolioMetrics metrics,
                                   LiquidityDefaults defaults, BigDecimal multiplier) {
        BigDecimal baseNav = metrics.baseNav();
        BigDecimal duration = metrics.modifiedDuration();
        BigDecimal pnl = ZERO;
        BigDecimal redemptionRate = ZERO;
        BigDecimal coverage = null;
        StringBuilder calc = new StringBuilder();

        if (shock.rateBp().signum() != 0
                && ("RATE".equals(shock.scenarioType()) || "COMPOSITE".equals(shock.scenarioType()))) {
            BigDecimal bp = shock.rateBp().multiply(multiplier);
            BigDecimal deltaY = bp.divide(TEN_THOUSAND, SCALE, RoundingMode.HALF_UP);
            BigDecimal componentPnl = duration.negate().multiply(deltaY).multiply(baseNav)
                    .setScale(SCALE, RoundingMode.HALF_UP);
            pnl = pnl.add(componentPnl);
            appendCalc(calc, "利率冲击", bp.toPlainString() + "bp",
                    "Δy=" + bp.toPlainString() + "/10000=" + deltaY.toPlainString()
                            + "; ΔP=-D_mod×Δy×NAV=-" + duration.toPlainString() + "×"
                            + deltaY.toPlainString() + "×" + baseNav.toPlainString()
                            + "=" + componentPnl.toPlainString());
        }
        if (shock.creditBp().signum() != 0
                && ("CREDIT_SPREAD".equals(shock.scenarioType()) || "COMPOSITE".equals(shock.scenarioType()))) {
            BigDecimal bp = shock.creditBp().multiply(multiplier);
            BigDecimal deltaSpread = bp.divide(TEN_THOUSAND, SCALE, RoundingMode.HALF_UP);
            BigDecimal componentPnl = duration.negate().multiply(deltaSpread).multiply(baseNav)
                    .setScale(SCALE, RoundingMode.HALF_UP);
            pnl = pnl.add(componentPnl);
            appendCalc(calc, "信用利差扩大", bp.toPlainString() + "bp",
                    "Δs=" + bp.toPlainString() + "/10000=" + deltaSpread.toPlainString()
                            + "; ΔP=-D_mod×Δs×NAV=-" + duration.toPlainString() + "×"
                            + deltaSpread.toPlainString() + "×" + baseNav.toPlainString()
                            + "=" + componentPnl.toPlainString());
        }
        if (shock.equityDropPct().signum() != 0
                && ("EQUITY".equals(shock.scenarioType()) || "COMPOSITE".equals(shock.scenarioType()))) {
            BigDecimal dropPct = shock.equityDropPct().multiply(multiplier);
            BigDecimal dropRate = dropPct.divide(HUNDRED, SCALE, RoundingMode.HALF_UP);
            BigDecimal componentPnl = baseNav.multiply(dropRate).negate().setScale(SCALE, RoundingMode.HALF_UP);
            pnl = pnl.add(componentPnl);
            appendCalc(calc, "权益净值回撤", dropPct.toPlainString() + "%",
                    "ΔP=-NAV×回撤率=-" + baseNav.toPlainString() + "×" + dropRate.toPlainString()
                            + "=" + componentPnl.toPlainString());
        }
        if (shock.redemptionRatePct().signum() != 0
                && ("LIQUIDITY".equals(shock.scenarioType()) || "COMPOSITE".equals(shock.scenarioType()))) {
            BigDecimal ratePct = shock.redemptionRatePct().multiply(multiplier);
            redemptionRate = ratePct.divide(HUNDRED, SCALE, RoundingMode.HALF_UP);
            BigDecimal redemptionAmt = baseNav.multiply(redemptionRate).setScale(SCALE, RoundingMode.HALF_UP);
            BigDecimal liquidatableAmt = baseNav.multiply(defaults.conversionCoeff())
                    .setScale(SCALE, RoundingMode.HALF_UP);
            BigDecimal loss = redemptionAmt.multiply(BigDecimal.ONE.subtract(defaults.conversionCoeff()))
                    .setScale(SCALE, RoundingMode.HALF_UP);
            pnl = pnl.subtract(loss);
            if (redemptionAmt.signum() == 0) {
                coverage = new BigDecimal("1.000000");
            } else {
                coverage = liquidatableAmt.divide(redemptionAmt, SCALE, RoundingMode.HALF_UP);
            }
            appendCalc(calc, "流动性赎回冲击", ratePct.toPlainString() + "%",
                    "赎回金额=NAV×赎回率=" + baseNav.toPlainString() + "×" + redemptionRate.toPlainString()
                            + "=" + redemptionAmt.toPlainString()
                            + "; 可变现金额=NAV×折算系数=" + baseNav.toPlainString() + "×"
                            + defaults.conversionCoeff().toPlainString() + "=" + liquidatableAmt.toPlainString()
                            + "; 覆盖率=可变现金额/赎回金额=" + coverage.toPlainString()
                            + "; 折算损失=赎回金额×(1-折算系数)=" + loss.toPlainString());
        }

        pnl = pnl.setScale(SCALE, RoundingMode.HALF_UP);
        BigDecimal shockedNav = baseNav.add(pnl).setScale(SCALE, RoundingMode.HALF_UP);
        BigDecimal navChangeRate = baseNav.signum() == 0
                ? ZERO : pnl.divide(baseNav, SCALE, RoundingMode.HALF_UP);
        String calcProc = calc.length() == 0
                ? "冲击幅度为0: 组合净值无变动, ΔP=0.000000"
                : calc + "; 组合合计ΔP=" + pnl.toPlainString()
                + "; 净值变动率=" + pnl.toPlainString() + "/" + baseNav.toPlainString()
                + "=" + navChangeRate.toPlainString();
        return new Outcome(pnl, navChangeRate, shockedNav, redemptionRate, coverage, calcProc);
    }

    private static void appendCalc(StringBuilder builder, String title, String shockText, String formula) {
        if (builder.length() > 0) {
            builder.append(" | ");
        }
        builder.append(title).append('(').append(shockText).append("): ").append(formula);
    }

    private ShockSpec parseShock(String scenarioType, Map<String, Object> params) {
        BigDecimal rateBp = ZERO;
        BigDecimal creditBp = ZERO;
        BigDecimal equityDropPct = ZERO;
        BigDecimal redemptionPct = ZERO;
        LiquidityDefaults defaults = loadLiquidityDefaults();
        switch (scenarioType) {
            case "RATE" -> rateBp = decimalParam(params, BigDecimal.ZERO,
                    "rateShiftBp", "rateBp", "shockBp", "interestRateBp", "shock");
            case "CREDIT_SPREAD" -> creditBp = decimalParam(params, BigDecimal.ZERO,
                    "creditSpreadBp", "creditBp", "spreadBp", "shockBp", "shock");
            case "EQUITY" -> equityDropPct = decimalParam(params, BigDecimal.ZERO,
                    "equityDropPct", "dropPct", "shockPct", "shock");
            case "LIQUIDITY" -> redemptionPct = decimalParam(params,
                    defaults.redemptionRate().multiply(HUNDRED).setScale(SCALE, RoundingMode.HALF_UP),
                    "redemptionRatePct", "redemptionRate", "redemptionShockPct", "shockPct", "shock");
            case "COMPOSITE" -> {
                rateBp = decimalParam(params, BigDecimal.ZERO, "rateShiftBp", "rateBp", "shockBp");
                creditBp = decimalParam(params, BigDecimal.ZERO, "creditSpreadBp", "creditBp", "spreadBp");
                equityDropPct = decimalParam(params, BigDecimal.ZERO, "equityDropPct", "dropPct", "shockPct");
                redemptionPct = decimalParam(params, ZERO, "redemptionRatePct", "redemptionRate");
            }
            default -> {
                rateBp = decimalParam(params, BigDecimal.ZERO, "rateShiftBp", "rateBp", "shockBp");
                creditBp = decimalParam(params, BigDecimal.ZERO, "creditSpreadBp", "creditBp", "spreadBp");
                equityDropPct = decimalParam(params, BigDecimal.ZERO, "equityDropPct", "dropPct", "shockPct");
                redemptionPct = decimalParam(params, ZERO, "redemptionRatePct", "redemptionRate");
            }
        }
        return new ShockSpec(scenarioType, rateBp, creditBp, equityDropPct, redemptionPct);
    }

    private Map<String, Object> readShockParams(Map<String, Object> scenario) {
        Object raw = scenario == null ? null : scenario.get("shockParams");
        if (raw == null && scenario != null) {
            raw = scenario.get("shockParamsJson");
        }
        if (raw instanceof Map<?, ?> map) {
            Map<String, Object> result = new LinkedHashMap<>();
            map.forEach((key, value) -> result.put(String.valueOf(key), value));
            return result;
        }
        if (raw instanceof String text && !text.isBlank()) {
            String trimmed = text.trim();
            if (trimmed.startsWith("\"")) {
                try {
                    trimmed = objectMapper.readValue(trimmed, String.class);
                } catch (Exception ignored) {
                    // keep original text
                }
            }
            try {
                Map<String, Object> parsed = objectMapper.readValue(trimmed,
                        new TypeReference<LinkedHashMap<String, Object>>() {
                        });
                return parsed == null ? Map.of() : parsed;
            } catch (Exception ex) {
                return Map.of();
            }
        }
        return Map.of();
    }

    private LiquidityDefaults loadLiquidityDefaults() {
        BigDecimal coefficientSum = BigDecimal.ZERO;
        BigDecimal redemptionSum = BigDecimal.ZERO;
        int count = 0;
        try {
            List<Map<String, Object>> rows = mysqlJdbc.queryForList(
                    "SELECT conversion_coeff, redemption_shock_rate FROM st_liquidity_coeff WHERE deleted = 0");
            for (Map<String, Object> row : rows) {
                BigDecimal coeff = toDecimal(row.get("conversion_coeff"));
                BigDecimal shock = toDecimal(row.get("redemption_shock_rate"));
                if (coeff != null) {
                    coefficientSum = coefficientSum.add(coeff);
                }
                if (shock != null) {
                    redemptionSum = redemptionSum.add(shock);
                }
                count++;
            }
        } catch (DataAccessException ex) {
            log.debug("Liquidity coefficients unavailable, using defaults: {}", ex.getMessage());
        }
        if (count == 0) {
            return new LiquidityDefaults(DEFAULT_CONVERSION_COEFF, DEFAULT_REDEMPTION_RATE);
        }
        BigDecimal divisor = new BigDecimal(count);
        return new LiquidityDefaults(
                coefficientSum.divide(divisor, SCALE, RoundingMode.HALF_UP),
                redemptionSum.divide(divisor, SCALE, RoundingMode.HALF_UP));
    }

    // ------------------------------------------------------------------ row builders

    private Map<String, Object> buildPortRow(StressExecutionRequest request,
                                             String portId,
                                             PortfolioMetrics metrics,
                                             Outcome light,
                                             Outcome middle,
                                             Outcome heavy,
                                             Date nextOpenStartDate,
                                             Timestamp auditTime) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("TEST_ID", request.testId());
        row.put("PORT_ID", portId);
        row.put("NET_ASSET", metrics.baseNav());
        row.put("LEVER_RATIO", new BigDecimal("1.000000"));
        row.put("NEXT_OPEN_START_DATE", nextOpenStartDate);
        row.put("REDEEM_RATIO_LIGHT", light.redemptionRate());
        row.put("REDEEM_RATIO_MIDDLE", middle.redemptionRate());
        row.put("REDEEM_RATIO_HEAVY", heavy.redemptionRate());
        row.put("NV_FALL_AMT_LIGHT", light.pnl());
        row.put("NV_FALL_AMT_MIDDLE", middle.pnl());
        row.put("NV_FALL_AMT_HEAVY", heavy.pnl());
        row.put("NET_VALUE_FALL_LIGHT", light.navChangeRate());
        row.put("NET_VALUE_FALL_MIDDLE", middle.navChangeRate());
        row.put("NET_VALUE_FALL_HEAVY", heavy.navChangeRate());
        row.put("PRESS_NV_LIGHT", light.shockedNav());
        row.put("PRESS_NV_MIDDLE", middle.shockedNav());
        row.put("PRESS_NV_HEAVY", heavy.shockedNav());
        row.put("FLOW_COMP_IND_LIGHT", light.coverageRatio());
        row.put("FLOW_COMP_IND_MIDDLE", middle.coverageRatio());
        row.put("FLOW_COMP_IND_HEAVY", heavy.coverageRatio());
        row.put("AVG_REMAIN_DURAION_CTH", metrics.modifiedDuration());
        row.put("P_INVESTER_PERCENT", DEFAULT_P_RATIO);
        row.put("I_INVESTER_PERCENT", DEFAULT_I_RATIO);
        row.put("INPUT_TYPE", "STRESSTEST");
        row.put("CREATE_USER", request.operator());
        row.put("CREATE_TIME", auditTime);
        row.put("UPDATE_USER", request.operator());
        row.put("UPDATE_TIME", auditTime);
        row.put("REMARK", "scenarioType=" + stringValue(request.scenario().get("scenarioType")));
        return row;
    }

    private Map<String, Object> buildAssetRow(StressExecutionRequest request,
                                              String portId,
                                              PortfolioMetrics metrics,
                                              Outcome light,
                                              Outcome middle,
                                              Outcome heavy,
                                              Date maturityDate,
                                              Timestamp auditTime) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("TEST_ID", request.testId());
        row.put("PORT_ID", portId);
        row.put("SEC_ID", portId + "_BOND");
        row.put("CODE", "BOND");
        row.put("MDATE", maturityDate);
        row.put("ST_OBJ_TYPE", "BOND");
        row.put("LIQ_COEF_TYPE", "BOND");
        row.put("LIQ_COEF_LIGHT", new BigDecimal("0.950000"));
        row.put("FULL_MV", metrics.baseNav());
        row.put("M_DURATION", metrics.modifiedDuration());
        row.put("DAY_BETA", new BigDecimal("0.000000"));
        row.put("NV_FALL_AMT_LIGHT", light.pnl());
        row.put("NV_FALL_AMT_MIDDLE", middle.pnl());
        row.put("NV_FALL_AMT_HEAVY", heavy.pnl());
        row.put("NET_VALUE_FALL_LIGHT", light.navChangeRate());
        row.put("NET_VALUE_FALL_MIDDLE", middle.navChangeRate());
        row.put("NET_VALUE_FALL_HEAVY", heavy.navChangeRate());
        row.put("PRESS_NV_LIGHT", light.shockedNav());
        row.put("PRESS_NV_MIDDLE", middle.shockedNav());
        row.put("PRESS_NV_HEAVY", heavy.shockedNav());
        row.put("ESTIMATE_LOSS_LIGHT", light.pnl().negate());
        row.put("ESTIMATE_LOSS_MIDDLE", middle.pnl().negate());
        row.put("ESTIMATE_LOSS_HEAVY", heavy.pnl().negate());
        row.put("OUPON_SPECIES", "固定利率");
        row.put("INPUT_TYPE", "STRESSTEST");
        row.put("CREATE_USER", request.operator());
        row.put("CREATE_TIME", auditTime);
        row.put("UPDATE_USER", request.operator());
        row.put("UPDATE_TIME", auditTime);
        row.put("REMARK", "portfolio=" + portId);
        return row;
    }

    private List<Map<String, Object>> buildExpRows(StressExecutionRequest request,
                                                   String portId,
                                                   String scenarioType,
                                                   Outcome light,
                                                   Outcome middle,
                                                   Outcome heavy,
                                                   Timestamp auditTime) {
        List<Map<String, Object>> rows = new ArrayList<>();
        addExpRows(rows, request, portId, scenarioType, "轻", light, auditTime);
        addExpRows(rows, request, portId, scenarioType, "中", middle, auditTime);
        addExpRows(rows, request, portId, scenarioType, "重", heavy, auditTime);
        return rows;
    }

    private void addExpRows(List<Map<String, Object>> rows,
                            StressExecutionRequest request,
                            String portId,
                            String scenarioType,
                            String level,
                            Outcome outcome,
                            Timestamp auditTime) {
        rows.add(expRow(request, portId, scenarioType, "NET_VALUE_FALL_AMT", level,
                outcome.pnl(), outcome.calcProc(), auditTime));
        rows.add(expRow(request, portId, scenarioType, "NET_VALUE_FALL_RATE", level,
                outcome.navChangeRate(), outcome.calcProc(), auditTime));
        if (outcome.coverageRatio() != null) {
            rows.add(expRow(request, portId, scenarioType, "FLOW_COMP_IND", level,
                    outcome.coverageRatio(), outcome.calcProc(), auditTime));
        }
    }

    private Map<String, Object> expRow(StressExecutionRequest request,
                                       String portId,
                                       String scenarioType,
                                       String indId,
                                       String level,
                                       BigDecimal indValue,
                                       String calcProc,
                                       Timestamp auditTime) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("TEST_ID", request.testId());
        row.put("PORT_ID", portId);
        row.put("CODE", scenarioType);
        row.put("IND_ID", indId);
        row.put("LEVEL", level);
        row.put("IND_VALUE", indValue);
        row.put("CALC_PROC", calcProc);
        row.put("INPUT_TYPE", "STRESSTEST");
        row.put("CREATE_USER", request.operator());
        row.put("CREATE_TIME", auditTime);
        row.put("UPDATE_USER", request.operator());
        row.put("UPDATE_TIME", auditTime);
        return row;
    }

    private void writeRows(String targetTable, List<String> keyColumns, List<String> columns,
                           List<Map<String, Object>> rows, String label) {
        if (rows.isEmpty()) {
            return;
        }
        List<Map<String, Object>> payloadRows = new ArrayList<>(rows.size());
        for (Map<String, Object> row : rows) {
            Map<String, Object> ordered = new LinkedHashMap<>();
            for (String column : columns) {
                ordered.put(column, row.get(column));
            }
            payloadRows.add(ordered);
        }
        DataSourceDialectSpi.BatchWritePlan plan = new DataSourceDialectSpi.BatchWritePlan(
                targetTable, keyColumns, columns, payloadRows,
                DataSourceDialectSpi.BatchWritePlan.WriteOperation.INSERT,
                Math.max(1, Math.min(payloadRows.size(), 1000)), true);
        DataSourceDialectSpi.BatchWriteResult result = collapseWriter.write(plan);
        if (result == null || !result.committed()) {
            throw new PlatformException(ErrorCode.ETL_WRITE_FAILED,
                    "压测结果写入失败(" + label + "): "
                            + (result == null ? "无返回" : result.errorMessage()));
        }
    }

    // ------------------------------------------------------------------ execution control

    private void ensureActive(StressExecutionRequest request) {
        if (cancellationRegistry.isCancelled(request.taskId())) {
            throw new CancelledSignal();
        }
        if (request.deadline() != null && Instant.now().isAfter(request.deadline())) {
            throw new PlatformException(ErrorCode.FIN_TIMEOUT, "压测任务执行超时");
        }
    }

    private void sleepWithCancellation(StressExecutionRequest request, long totalMs) {
        long remaining = totalMs;
        while (remaining > 0) {
            ensureActive(request);
            long slice = Math.min(remaining, 50L);
            try {
                Thread.sleep(slice);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                throw new CancelledSignal();
            }
            remaining -= slice;
        }
    }

    // ------------------------------------------------------------------ parsing helpers

    private static String normalizeScenarioType(String raw) {
        if (raw == null || raw.isBlank()) {
            return "RATE";
        }
        String value = raw.trim();
        return switch (value) {
            case "利率" -> "RATE";
            case "信用利差" -> "CREDIT_SPREAD";
            case "权益" -> "EQUITY";
            case "流动性" -> "LIQUIDITY";
            case "综合" -> "COMPOSITE";
            default -> value.toUpperCase(Locale.ROOT);
        };
    }

    private static BigDecimal decimalParam(Map<String, Object> params, BigDecimal fallback,
                                           String... names) {
        if (params == null || params.isEmpty()) {
            return fallback;
        }
        for (Map.Entry<String, Object> entry : params.entrySet()) {
            String key = normalizeKey(entry.getKey());
            for (String name : names) {
                if (key.equals(normalizeKey(name))) {
                    BigDecimal value = toDecimal(entry.getValue());
                    if (value != null) {
                        return value;
                    }
                }
            }
        }
        return fallback;
    }

    private BigDecimal overrideDecimal(Map<String, Object> parameters, String key, String portId) {
        if (parameters == null || parameters.isEmpty()) {
            return null;
        }
        Object direct = parameters.get(key);
        if (direct instanceof Map<?, ?> map) {
            Object value = map.get(portId);
            if (value != null) {
                return toDecimal(value);
            }
        } else if (direct != null) {
            return toDecimal(direct);
        }
        for (Map.Entry<String, Object> entry : parameters.entrySet()) {
            if (normalizeKey(entry.getKey()).equals(normalizeKey(key))) {
                Object value = entry.getValue();
                if (value instanceof Map<?, ?> map) {
                    Object portValue = map.get(portId);
                    return portValue == null ? null : toDecimal(portValue);
                }
                return toDecimal(value);
            }
        }
        return null;
    }

    private static BigDecimal toDecimal(Object raw) {
        if (raw == null) {
            return null;
        }
        if (raw instanceof BigDecimal decimal) {
            return decimal;
        }
        if (raw instanceof Number number) {
            return new BigDecimal(number.toString());
        }
        String text = String.valueOf(raw).trim();
        if (text.isEmpty()) {
            return null;
        }
        try {
            return new BigDecimal(text);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static String stringValue(Object raw) {
        return raw == null ? null : String.valueOf(raw);
    }

    private static String normalizeKey(String key) {
        return key == null ? "" : key.toLowerCase(Locale.ROOT).replace("_", "").replace("-", "");
    }

    public record PortfolioMetrics(BigDecimal baseNav, BigDecimal modifiedDuration) {
    }

    private record LiquidityDefaults(BigDecimal conversionCoeff, BigDecimal redemptionRate) {
    }

    private record ShockSpec(String scenarioType, BigDecimal rateBp, BigDecimal creditBp,
                             BigDecimal equityDropPct, BigDecimal redemptionRatePct) {
    }

    private record Outcome(BigDecimal pnl, BigDecimal navChangeRate, BigDecimal shockedNav,
                           BigDecimal redemptionRate, BigDecimal coverageRatio, String calcProc) {
    }

    private static final class CancelledSignal extends RuntimeException {
        private CancelledSignal() {
            super(null, null, false, false);
        }
    }
}
