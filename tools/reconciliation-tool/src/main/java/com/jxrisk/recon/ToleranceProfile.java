package com.jxrisk.recon;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.EnumMap;
import java.util.Map;

/**
 * Financial numeric tolerance profile by field category. Defaults follow the Phase 1
 * reconciliation baseline:
 * AMOUNT 0.01, NAV 0.0001, RATE/RATIO 1e-8, RISK_METRIC 1e-4, COUNT 0.
 * A pair is within tolerance when {@code abs <= absTol || rel <= relTol}.
 */
public final class ToleranceProfile {

    public enum Category {
        AMOUNT, NAV, RATE, RATIO, RISK_METRIC, COUNT, PRICE, DATE, STRING, BOOLEAN, ID;

        public boolean isNumeric() {
            return this == AMOUNT || this == NAV || this == RATE || this == RATIO
                    || this == RISK_METRIC || this == COUNT || this == PRICE;
        }
    }

    public record Tolerance(BigDecimal absTol, BigDecimal relTol, int defaultScale) {
        public boolean within(BigDecimal absDelta, BigDecimal relDelta) {
            if (absTol != null && absDelta.compareTo(absTol) <= 0) {
                return true;
            }
            return relTol != null && relDelta.compareTo(relTol) <= 0;
        }
    }

    public record ToleranceOverride(BigDecimal absTol, BigDecimal relTol) {
    }

    private final EnumMap<Category, Tolerance> tolerances;

    private ToleranceProfile(EnumMap<Category, Tolerance> tolerances) {
        this.tolerances = tolerances;
    }

    public static ToleranceProfile defaults() {
        EnumMap<Category, Tolerance> map = new EnumMap<>(Category.class);
        map.put(Category.AMOUNT, new Tolerance(new BigDecimal("0.01"), new BigDecimal("1e-9"), 2));
        map.put(Category.NAV, new Tolerance(new BigDecimal("0.0001"), new BigDecimal("1e-9"), 4));
        map.put(Category.RATE, new Tolerance(new BigDecimal("1e-8"), new BigDecimal("1e-8"), 8));
        map.put(Category.RATIO, new Tolerance(new BigDecimal("1e-8"), new BigDecimal("1e-8"), 8));
        map.put(Category.RISK_METRIC, new Tolerance(new BigDecimal("1e-4"), new BigDecimal("1e-8"), 4));
        map.put(Category.COUNT, new Tolerance(BigDecimal.ZERO, BigDecimal.ZERO, 0));
        map.put(Category.PRICE, new Tolerance(new BigDecimal("1e-4"), new BigDecimal("1e-9"), 4));
        map.put(Category.DATE, new Tolerance(BigDecimal.ZERO, BigDecimal.ZERO, 0));
        map.put(Category.STRING, new Tolerance(BigDecimal.ZERO, BigDecimal.ZERO, 0));
        map.put(Category.BOOLEAN, new Tolerance(BigDecimal.ZERO, BigDecimal.ZERO, 0));
        map.put(Category.ID, new Tolerance(BigDecimal.ZERO, BigDecimal.ZERO, 0));
        return new ToleranceProfile(map);
    }

    public ToleranceProfile withOverrides(Map<String, ToleranceOverride> overrides) {
        EnumMap<Category, Tolerance> copy = new EnumMap<>(this.tolerances);
        if (overrides != null) {
            for (Map.Entry<String, ToleranceOverride> entry : overrides.entrySet()) {
                Category category;
                try {
                    category = Category.valueOf(entry.getKey().toUpperCase(java.util.Locale.ROOT));
                } catch (IllegalArgumentException ex) {
                    throw new ManifestModel.ConfigException(
                            "toleranceProfile has unknown category: " + entry.getKey());
                }
                Tolerance current = copy.get(category);
                ToleranceOverride override = entry.getValue();
                BigDecimal abs = override.absTol() != null ? override.absTol() : current.absTol();
                BigDecimal rel = override.relTol() != null ? override.relTol() : current.relTol();
                copy.put(category, new Tolerance(abs, rel, current.defaultScale()));
            }
        }
        return new ToleranceProfile(copy);
    }

    public Tolerance forCategory(Category category) {
        Tolerance tolerance = tolerances.get(category);
        return tolerance == null
                ? new Tolerance(BigDecimal.ZERO, BigDecimal.ZERO, 0)
                : tolerance;
    }

    public static BigDecimal relativeDelta(BigDecimal absDelta, BigDecimal oldValue, BigDecimal newValue, int scale) {
        BigDecimal minUnit = BigDecimal.ONE.movePointLeft(Math.max(0, scale));
        BigDecimal denominator = oldValue.abs().max(newValue.abs()).max(minUnit);
        return absDelta.divide(denominator, MathContext.DECIMAL128);
    }
}
