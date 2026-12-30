package com.jxrisk.app.features.stresstest.engine;

import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.ext.api.ErrorCode;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Synchronous {@code riskfactorcalc} sensitivity simulation. Computes estimated P&amp;L,
 * shocked NAV and NAV change rate with {@link BigDecimal} only, returning the formula
 * explanation without persisting any task or result rows.
 */
@Service
@ConditionalOnProperty(name = "features.stresstest.enabled", havingValue = "true", matchIfMissing = true)
public class RiskFactorCalcService {

    private static final int SCALE = 6;
    private static final BigDecimal ZERO = new BigDecimal("0.000000");
    private static final BigDecimal TEN_THOUSAND = new BigDecimal("10000");
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private final LocalDeterministicStressEngine localEngine;

    public RiskFactorCalcService(LocalDeterministicStressEngine localEngine) {
        this.localEngine = localEngine;
    }

    public Map<String, Object> simulate(Map<String, Object> body) {
        Map<String, Object> input = body == null ? Map.of() : body;
        String portId = requireText(input, "portId", "组合代码 portId 不能为空");
        LocalDate bizDate = parseDate(optionalText(input, "bizDate"), LocalDate.now());
        String factorType = normalizeFactorType(
                optionalText(input, "factorType") != null ? optionalText(input, "factorType")
                        : optionalText(input, "factor"));

        BigDecimal baseNavOverride = decimalValue(firstNonNull(lookup(input, "baseNav"), lookup(input, "nav")));
        BigDecimal durationOverride = decimalValue(firstNonNull(
                lookup(input, "modifiedDuration"),
                firstNonNull(lookup(input, "duration"), lookup(input, "dMod"))));
        LocalDeterministicStressEngine.PortfolioMetrics metrics =
                localEngine.loadPortfolioMetrics(portId, bizDate);
        BigDecimal baseNav = (baseNavOverride == null ? metrics.baseNav() : baseNavOverride)
                .setScale(SCALE, RoundingMode.HALF_UP);
        BigDecimal duration = (durationOverride == null ? metrics.modifiedDuration() : durationOverride)
                .setScale(SCALE, RoundingMode.HALF_UP);
        if (baseNav.signum() <= 0) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "组合净值 baseNav 必须大于0");
        }

        BigDecimal pnl;
        BigDecimal shockedNav;
        BigDecimal drawdownPct;
        String calcProc;
        if ("RATE".equals(factorType) || "CREDIT_SPREAD".equals(factorType)) {
            BigDecimal shockBp = requireDecimal(firstNonNull(
                    lookup(input, "shockBp"),
                    firstNonNull(lookup(input, "bp"), lookup(input, "shock"))), "因子冲击 shockBp 不能为空");
            BigDecimal deltaY = shockBp.divide(TEN_THOUSAND, SCALE, RoundingMode.HALF_UP);
            pnl = duration.negate().multiply(deltaY).multiply(baseNav)
                    .setScale(SCALE, RoundingMode.HALF_UP);
            shockedNav = baseNav.add(pnl).setScale(SCALE, RoundingMode.HALF_UP);
            drawdownPct = pnl.divide(baseNav, SCALE, RoundingMode.HALF_UP)
                    .multiply(HUNDRED).setScale(SCALE, RoundingMode.HALF_UP);
            String label = "RATE".equals(factorType) ? "利率平行冲击" : "信用利差扩大冲击";
            calcProc = label + ": shockBp=" + shockBp.stripTrailingZeros().toPlainString()
                    + "bp; Δy=" + shockBp.stripTrailingZeros().toPlainString() + "/10000="
                    + deltaY.toPlainString()
                    + "; ΔP=-D_mod×Δy×NAV=-" + duration.toPlainString() + "×"
                    + deltaY.toPlainString() + "×" + baseNav.toPlainString()
                    + "=" + pnl.toPlainString()
                    + "; shockedNav=NAV+ΔP=" + baseNav.toPlainString() + "+" + pnl.toPlainString()
                    + "=" + shockedNav.toPlainString()
                    + "; 净值变动率=ΔP/NAV×100%=" + drawdownPct.toPlainString() + "%";
        } else if ("EQUITY".equals(factorType)) {
            BigDecimal shockPct = requireDecimal(firstNonNull(
                    lookup(input, "shockPct"),
                    firstNonNull(lookup(input, "pct"), lookup(input, "shock"))), "因子冲击 shockPct 不能为空");
            BigDecimal dropRate = shockPct.divide(HUNDRED, SCALE, RoundingMode.HALF_UP);
            pnl = baseNav.multiply(dropRate).negate().setScale(SCALE, RoundingMode.HALF_UP);
            shockedNav = baseNav.add(pnl).setScale(SCALE, RoundingMode.HALF_UP);
            drawdownPct = shockPct.negate().setScale(SCALE, RoundingMode.HALF_UP);
            calcProc = "权益净值回撤冲击: shockPct=" + shockPct.stripTrailingZeros().toPlainString()
                    + "%; ΔP=-NAV×shockPct/100=-" + baseNav.toPlainString() + "×"
                    + dropRate.toPlainString() + "=" + pnl.toPlainString()
                    + "; shockedNav=NAV+ΔP=" + shockedNav.toPlainString()
                    + "; 净值变动率=-" + shockPct.stripTrailingZeros().toPlainString() + "%";
        } else if ("LIQUIDITY".equals(factorType)) {
            BigDecimal redemptionPct = requireDecimal(firstNonNull(
                    lookup(input, "shockPct"),
                    firstNonNull(lookup(input, "redemptionRatePct"), lookup(input, "shock"))),
                    "因子冲击 shockPct 不能为空");
            BigDecimal rate = redemptionPct.divide(HUNDRED, SCALE, RoundingMode.HALF_UP);
            BigDecimal redemptionAmt = baseNav.multiply(rate).setScale(SCALE, RoundingMode.HALF_UP);
            pnl = redemptionAmt.negate().setScale(SCALE, RoundingMode.HALF_UP);
            shockedNav = baseNav.add(pnl).setScale(SCALE, RoundingMode.HALF_UP);
            drawdownPct = pnl.divide(baseNav, SCALE, RoundingMode.HALF_UP)
                    .multiply(HUNDRED).setScale(SCALE, RoundingMode.HALF_UP);
            calcProc = "流动性赎回冲击: 赎回率=" + redemptionPct.stripTrailingZeros().toPlainString()
                    + "%; 赎回金额=NAV×赎回率=" + baseNav.toPlainString() + "×" + rate.toPlainString()
                    + "=" + redemptionAmt.toPlainString()
                    + "; ΔP=-赎回金额=" + pnl.toPlainString()
                    + "; shockedNav=NAV+ΔP=" + shockedNav.toPlainString();
        } else {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER,
                    "不支持的风险因子类型: " + factorType);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("portId", portId);
        result.put("baseNav", baseNav);
        result.put("shockedNav", shockedNav);
        result.put("pnl", pnl);
        result.put("drawdownPct", drawdownPct);
        result.put("calcProc", calcProc);
        return result;
    }

    private static String normalizeFactorType(String raw) {
        if (raw == null || raw.isBlank()) {
            return "RATE";
        }
        String value = raw.trim();
        return switch (value) {
            case "利率", "INTEREST_RATE", "INTEREST" -> "RATE";
            case "信用利差", "CREDIT", "SPREAD" -> "CREDIT_SPREAD";
            case "权益", "EQUITY_SHOCK" -> "EQUITY";
            case "流动性", "LIQUIDITY_SHOCK" -> "LIQUIDITY";
            default -> value.toUpperCase(Locale.ROOT);
        };
    }

    private static LocalDate parseDate(String raw, LocalDate fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        try {
            return LocalDate.parse(raw.trim());
        } catch (RuntimeException ex) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "bizDate 格式非法: " + raw);
        }
    }

    private static BigDecimal decimalValue(Object raw) {
        if (raw == null || String.valueOf(raw).isBlank()) {
            return null;
        }
        if (raw instanceof BigDecimal decimal) {
            return decimal;
        }
        try {
            return new BigDecimal(String.valueOf(raw).trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static BigDecimal requireDecimal(Object raw, String message) {
        if (raw == null || String.valueOf(raw).isBlank()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, message);
        }
        try {
            return new BigDecimal(String.valueOf(raw).trim());
        } catch (NumberFormatException ex) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, message);
        }
    }

    private static String requireText(Map<String, Object> map, String key, String message) {
        String value = optionalText(map, key);
        if (value == null || value.isBlank()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, message);
        }
        return value.trim();
    }

    private static String optionalText(Map<String, Object> map, String key) {
        Object value = lookup(map, key);
        if (value == null) {
            return null;
        }
        String text = String.valueOf(value).trim();
        return text.isEmpty() ? null : text;
    }

    private static Object firstNonNull(Object first, Object second) {
        return first != null ? first : second;
    }

    private static Object lookup(Map<String, Object> map, String key) {
        if (map == null) {
            return null;
        }
        if (map.containsKey(key)) {
            return map.get(key);
        }
        String target = normalizeKey(key);
        for (Map.Entry<String, Object> entry : map.entrySet()) {
            if (entry.getKey() != null && normalizeKey(entry.getKey()).equals(target)) {
                return entry.getValue();
            }
        }
        return null;
    }

    private static String normalizeKey(String key) {
        return key == null ? "" : key.toLowerCase(Locale.ROOT).replace("_", "").replace("-", "");
    }
}
