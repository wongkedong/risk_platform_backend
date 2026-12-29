package com.jxrisk.recon;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Structure-first diff engine with financial precision tolerances and the three-level
 * difference classification: BLOCKER, KNOWN_LEGACY_BUG_FIX and ACCEPTABLE_PRECISION_TAIL.
 */
public final class DiffEngine {

    public static final String BLOCKER = "BLOCKER";
    public static final String KNOWN_LEGACY_BUG_FIX = "KNOWN_LEGACY_BUG_FIX";
    public static final String ACCEPTABLE_PRECISION_TAIL = "ACCEPTABLE_PRECISION_TAIL";

    public static final String STATUS_PASS = "PASS";
    public static final String STATUS_WARN = "WARN";
    public static final String STATUS_FAIL = "FAIL";

    public record Diff(
            String level,
            String column,
            String key,
            String oldValue,
            String newValue,
            String delta,
            String deltaRel,
            String tolerance,
            String ruleRef,
            String ticket,
            String reason) {
    }

    public record Structural(
            int missingColumns,
            int extraColumns,
            int typeMismatches,
            List<String> messages) {
    }

    public record RowsStat(
            long oldRows,
            long newRows,
            long matched,
            long unmatchedOld,
            long unmatchedNew,
            long duplicates) {
    }

    public record CaseResult(
            String caseId,
            String sampleType,
            String title,
            String status,
            Structural structural,
            RowsStat rows,
            List<Diff> diffs,
            double tailRatio,
            int blockers,
            int knownBugs,
            int tails,
            int unapprovedKnownBugs,
            int overThresholdTails,
            String reason) {
    }

    public CaseResult compare(ManifestModel.CaseSpec spec,
                              ManifestModel.Schema schema,
                              List<Map<String, Object>> oldRows,
                              List<Map<String, Object>> newRows,
                              ToleranceProfile profile,
                              List<ManifestModel.ApprovedKnownBug> approvedKnownBugs,
                              double maxTailRatio,
                              int maxTailRows) {
        Set<String> ignored = new HashSet<>(spec.ignoreColumns());
        List<ManifestModel.ColumnSchema> columns = new ArrayList<>();
        for (ManifestModel.ColumnSchema column : schema.columns()) {
            if (column.ignore()) {
                ignored.add(column.name());
            } else if (!ignored.contains(column.name())) {
                columns.add(column);
            }
        }
        Map<String, ManifestModel.ColumnSchema> columnMap = new LinkedHashMap<>();
        for (ManifestModel.ColumnSchema column : columns) {
            columnMap.put(column.name(), column);
        }
        for (String keyColumn : spec.keyColumns()) {
            if (!columnMap.containsKey(keyColumn)) {
                throw new ManifestModel.ConfigException(
                        "case " + spec.caseId() + " key column not found in schema: " + keyColumn);
            }
        }

        List<String> structuralMessages = new ArrayList<>();
        Set<String> schemaColumns = new LinkedHashSet<>(columnMap.keySet());
        Set<String> oldColumns = actualColumns(oldRows, ignored, schemaColumns);
        Set<String> newColumns = actualColumns(newRows, ignored, schemaColumns);

        Set<String> missing = new LinkedHashSet<>();
        for (String col : union(oldColumns, schemaColumns)) {
            if (!newColumns.contains(col)) {
                missing.add(col);
            }
        }
        Set<String> extra = new LinkedHashSet<>();
        for (String col : newColumns) {
            if (!oldColumns.contains(col)) {
                extra.add(col);
            }
        }
        for (String col : missing) {
            structuralMessages.add("missing column in new result: " + col);
        }
        for (String col : extra) {
            structuralMessages.add("extra column in new result: " + col);
        }

        int typeMismatches = 0;
        for (ManifestModel.ColumnSchema column : columns) {
            String compatibility = checkTypeCompatibility(column);
            if (compatibility != null) {
                typeMismatches++;
                structuralMessages.add(compatibility);
            }
        }

        List<Diff> diffs = new ArrayList<>();
        int unapprovedKnownBugs = 0;
        int overThresholdTails = 0;

        if (!missing.isEmpty() || !extra.isEmpty() || typeMismatches > 0) {
            diffs.add(new Diff(BLOCKER, "(structure)", "", "", "", null, null, null,
                    "STRUCTURE", null,
                    "structural check failed: missing=" + missing + ", extra=" + extra
                            + ", typeMismatches=" + typeMismatches));
        }

        // Normalize rows once per side.
        Map<String, Map<String, DataNormalizer.NormalizedValue>> oldByKey = new LinkedHashMap<>();
        Map<String, Map<String, DataNormalizer.NormalizedValue>> newByKey = new LinkedHashMap<>();
        long oldDuplicates = indexRows(oldRows, spec, columnMap, profile, oldByKey, diffs, "old");
        long newDuplicates = indexRows(newRows, spec, columnMap, profile, newByKey, diffs, "new");
        long duplicates = oldDuplicates + newDuplicates;

        long unmatchedOld = 0;
        long unmatchedNew = 0;
        if (oldRows.size() != newRows.size() && !(spec.emptyEquivalent() && oldRows.isEmpty() && newRows.isEmpty())) {
            diffs.add(new Diff(BLOCKER, "(rowCount)", "", String.valueOf(oldRows.size()),
                    String.valueOf(newRows.size()), null, null, null, "ROW_COUNT", null,
                    "row count mismatch: old=" + oldRows.size() + ", new=" + newRows.size()));
        }
        for (String key : oldByKey.keySet()) {
            if (!newByKey.containsKey(key)) {
                unmatchedOld++;
                diffs.add(new Diff(BLOCKER, "(key)", key, key, "", null, null, null,
                        "KEY_SET", null, "key present in old result but missing in new result"));
            }
        }
        for (String key : newByKey.keySet()) {
            if (!oldByKey.containsKey(key)) {
                unmatchedNew++;
                diffs.add(new Diff(BLOCKER, "(key)", key, "", key, null, null, null,
                        "KEY_SET", null, "key present in new result but absent in old result"));
            }
        }

        long matched = 0;
        List<ExpectedDecision> decisions = new ArrayList<>();
        for (Map.Entry<String, Map<String, DataNormalizer.NormalizedValue>> entry : oldByKey.entrySet()) {
            String key = entry.getKey();
            Map<String, DataNormalizer.NormalizedValue> newRow = newByKey.get(key);
            if (newRow == null) {
                continue;
            }
            matched++;
            Map<String, DataNormalizer.NormalizedValue> oldRow = entry.getValue();
            for (ManifestModel.ColumnSchema column : columns) {
                DataNormalizer.NormalizedValue oldValue = oldRow.get(column.name());
                DataNormalizer.NormalizedValue newValue = newRow.get(column.name());
                if (oldValue == null) {
                    oldValue = new DataNormalizer.NormalizedValue(
                            DataNormalizer.ValueKind.MISSING, null, null, null);
                }
                if (newValue == null) {
                    newValue = new DataNormalizer.NormalizedValue(
                            DataNormalizer.ValueKind.MISSING, null, null, null);
                }
                if (DataNormalizer.valuesEqual(oldValue, newValue)) {
                    continue;
                }
                Decision decision = compareCell(spec, column, key, oldValue, newValue,
                        profile, approvedKnownBugs);
                if (decision.kind() == DecisionKind.KNOWN) {
                    diffs.add(decision.diff());
                } else if (decision.kind() == DecisionKind.TAIL) {
                    decisions.add(new ExpectedDecision(column, key, decision.diff()));
                } else if (decision.kind() == DecisionKind.UNAPPROVED_KNOWN) {
                    unapprovedKnownBugs++;
                    diffs.add(decision.diff());
                } else {
                    diffs.add(decision.diff());
                }
            }
        }

        // Apply tail policy: red-line columns are always blockers; tail ratio and row caps gate the rest.
        int tailRowCount = 0;
        Map<String, Integer> tailRowsByKey = new LinkedHashMap<>();
        List<Diff> tailDiffs = new ArrayList<>();
        for (ExpectedDecision pending : decisions) {
            Diff diff = pending.diff();
            if (pending.column().redLine()) {
                diffs.add(new Diff(BLOCKER, diff.column(), diff.key(), diff.oldValue(), diff.newValue(),
                        diff.delta(), diff.deltaRel(), diff.tolerance(), diff.ruleRef(), diff.ticket(),
                        "precision tail touches red-line column"));
            } else {
                tailDiffs.add(diff);
                tailRowsByKey.merge(diff.key(), 1, Integer::sum);
            }
        }
        tailRowCount = tailRowsByKey.size();
        BigDecimal ratio = matched <= 0
                ? BigDecimal.ZERO
                : BigDecimal.valueOf(tailRowCount)
                .divide(BigDecimal.valueOf(matched), MathContext.DECIMAL128);
        boolean overRatio = ratio.compareTo(BigDecimal.valueOf(maxTailRatio)) > 0;
        boolean overRows = tailRowCount > maxTailRows;
        if (overRatio || overRows) {
            for (Diff diff : tailDiffs) {
                overThresholdTails++;
                diffs.add(new Diff(BLOCKER, diff.column(), diff.key(), diff.oldValue(), diff.newValue(),
                        diff.delta(), diff.deltaRel(), diff.tolerance(), diff.ruleRef(), diff.ticket(),
                        "precision tail exceeds threshold (rows=" + tailRowCount
                                + ", ratio=" + ratio.stripTrailingZeros().toPlainString() + ")"));
            }
        } else {
            diffs.addAll(tailDiffs);
        }

        int blockers = 0;
        int knownBugs = 0;
        int tails = 0;
        for (Diff diff : diffs) {
            if (BLOCKER.equals(diff.level())) {
                blockers++;
            } else if (KNOWN_LEGACY_BUG_FIX.equals(diff.level())) {
                knownBugs++;
            } else if (ACCEPTABLE_PRECISION_TAIL.equals(diff.level())) {
                tails++;
            }
        }
        String status;
        if (blockers > 0 || !structuralMessages.isEmpty()) {
            status = STATUS_FAIL;
        } else if (tails > 0) {
            status = STATUS_WARN;
        } else {
            status = STATUS_PASS;
        }
        String reason = status.equals(STATUS_PASS) ? "all checks passed"
                : status.equals(STATUS_WARN) ? "precision tails within allowed threshold"
                : "blocking differences detected";
        return new CaseResult(
                spec.caseId(),
                spec.sampleType(),
                spec.title(),
                status,
                new Structural(missing.size(), extra.size(), typeMismatches, List.copyOf(structuralMessages)),
                new RowsStat(oldRows.size(), newRows.size(), matched, unmatchedOld, unmatchedNew, duplicates),
                List.copyOf(diffs),
                ratio.doubleValue(),
                blockers,
                knownBugs,
                tails,
                unapprovedKnownBugs,
                overThresholdTails,
                reason);
    }

    private Set<String> actualColumns(List<Map<String, Object>> rows, Set<String> ignored, Set<String> fallback) {
        if (rows.isEmpty()) {
            return new LinkedHashSet<>(fallback);
        }
        Set<String> columns = new LinkedHashSet<>();
        for (Map<String, Object> row : rows) {
            if (row == null) {
                continue;
            }
            for (String key : row.keySet()) {
                if (key != null && !ignored.contains(key)) {
                    columns.add(key);
                }
            }
        }
        return columns;
    }

    private static Set<String> union(Set<String> left, Set<String> right) {
        Set<String> result = new LinkedHashSet<>(left);
        result.addAll(right);
        return result;
    }

    private static String checkTypeCompatibility(ManifestModel.ColumnSchema column) {
        String oldType = column.oldLogicalType() == null ? column.logicalType() : column.oldLogicalType();
        String newType = column.newLogicalType() == null ? column.logicalType() : column.newLogicalType();
        String oldUpper = oldType == null ? "" : oldType.trim().toUpperCase(Locale.ROOT);
        String newUpper = newType == null ? "" : newType.trim().toUpperCase(Locale.ROOT);
        boolean oldDecimal = oldUpper.contains("DECIMAL") || oldUpper.contains("NUMERIC");
        boolean newFloating = newUpper.contains("DOUBLE") || newUpper.contains("FLOAT");
        if (oldDecimal && newFloating) {
            return "type downgrade forbidden on column " + column.name() + ": " + oldType + " -> " + newType;
        }
        if (column.oldScale() != null && column.newScale() != null && column.newScale() < column.oldScale()) {
            return "precision downgrade forbidden on column " + column.name()
                    + ": scale " + column.oldScale() + " -> " + column.newScale();
        }
        return null;
    }

    private long indexRows(List<Map<String, Object>> rows,
                           ManifestModel.CaseSpec spec,
                           Map<String, ManifestModel.ColumnSchema> columnMap,
                           ToleranceProfile profile,
                           Map<String, Map<String, DataNormalizer.NormalizedValue>> target,
                           List<Diff> diffs,
                           String side) {
        long duplicateCount = 0;
        for (int i = 0; i < rows.size(); i++) {
            Map<String, Object> rawRow = rows.get(i);
            Map<String, DataNormalizer.NormalizedValue> normalized = new LinkedHashMap<>();
            for (ManifestModel.ColumnSchema column : columnMap.values()) {
                boolean present = rawRow != null && rawRow.containsKey(column.name());
                Object raw = present ? rawRow.get(column.name()) : null;
                normalized.put(column.name(), DataNormalizer.normalize(raw, present, column, profile));
            }
            StringBuilder keyBuilder = new StringBuilder();
            for (String keyColumn : spec.keyColumns()) {
                DataNormalizer.NormalizedValue keyValue = normalized.get(keyColumn);
                if (keyBuilder.length() > 0) {
                    keyBuilder.append('|');
                }
                keyBuilder.append(keyValue == null ? "" : keyValue.display());
                if (keyValue != null && (keyValue.kind() == DataNormalizer.ValueKind.NON_FINITE
                        || keyValue.kind() == DataNormalizer.ValueKind.INVALID)) {
                    diffs.add(new Diff(BLOCKER, keyColumn, keyBuilder.toString(), side + " key value invalid",
                            keyValue.display(), null, null, null, "KEY_INVALID", null,
                            "non-finite or invalid key value in " + side + " result"));
                }
            }
            String key = keyBuilder.toString();
            if (target.containsKey(key)) {
                duplicateCount++;
                diffs.add(new Diff(BLOCKER, "(key)", key, key, key, null, null, null,
                        "DUPLICATE_KEY", null, "duplicate key in " + side + " result"));
            } else {
                target.put(key, normalized);
            }
        }
        return duplicateCount;
    }

    private Decision compareCell(ManifestModel.CaseSpec spec,
                                 ManifestModel.ColumnSchema column,
                                 String key,
                                 DataNormalizer.NormalizedValue oldValue,
                                 DataNormalizer.NormalizedValue newValue,
                                 ToleranceProfile profile,
                                 List<ManifestModel.ApprovedKnownBug> approvedKnownBugs) {
        String oldDisplay = oldValue.display();
        String newDisplay = newValue.display();
        if (oldValue.kind() == DataNormalizer.ValueKind.NON_FINITE
                || newValue.kind() == DataNormalizer.ValueKind.NON_FINITE) {
            return Decision.blocker(new Diff(BLOCKER, column.name(), key, oldDisplay, newDisplay,
                    null, null, null, "NON_FINITE", null,
                    "NaN/Infinity detected (old=" + oldValue.kind() + ", new=" + newValue.kind() + ")"));
        }
        if (oldValue.kind() == DataNormalizer.ValueKind.INVALID
                || newValue.kind() == DataNormalizer.ValueKind.INVALID) {
            return Decision.blocker(new Diff(BLOCKER, column.name(), key, oldDisplay, newDisplay,
                    null, null, null, "INVALID_VALUE", null,
                    "unparseable or out-of-range value (old=" + oldValue.kind()
                            + ", new=" + newValue.kind() + ")"));
        }

        if (oldValue.kind() != newValue.kind()) {
            return resolveExpected(spec, column, key, oldDisplay, newDisplay, null, null, null,
                    approvedKnownBugs,
                    "value kind mismatch: old=" + oldValue.kind() + "(" + oldDisplay + "), new="
                            + newValue.kind() + "(" + newDisplay + ")");
        }

        if (oldValue.isNumeric() && newValue.isNumeric()) {
            BigDecimal oldNumber = oldValue.number();
            BigDecimal newNumber = newValue.number();
            BigDecimal absDelta = newNumber.subtract(oldNumber).abs();
            if (absDelta.signum() == 0) {
                return Decision.equal();
            }
            ToleranceProfile.Tolerance tolerance = profile.forCategory(column.category());
            int scale = column.outputScale() != null ? column.outputScale() : tolerance.defaultScale();
            BigDecimal relDelta = ToleranceProfile.relativeDelta(absDelta, oldNumber, newNumber, scale);
            String toleranceText = "abs<=" + tolerance.absTol().toPlainString()
                    + " || rel<=" + tolerance.relTol().toPlainString();
            boolean within = tolerance.within(absDelta, relDelta);
            if (within) {
                Decision expected = matchExpected(spec, column, key, oldDisplay, newDisplay,
                        approvedKnownBugs, absDelta.toPlainString(), relDelta.toPlainString());
                if (expected != null) {
                    return expected;
                }
                return Decision.tail(new Diff(ACCEPTABLE_PRECISION_TAIL, column.name(), key, oldDisplay,
                        newDisplay, absDelta.toPlainString(), relDelta.toPlainString(), toleranceText,
                        "TOLERANCE", null, "within tolerance (precision tail)"));
            }
            return resolveExpected(spec, column, key, oldDisplay, newDisplay,
                    absDelta.toPlainString(), relDelta.toPlainString(), toleranceText,
                    approvedKnownBugs,
                    "numeric difference exceeds tolerance (abs=" + absDelta.toPlainString()
                            + ", rel=" + relDelta.toPlainString() + ")");
        }

        return resolveExpected(spec, column, key, oldDisplay, newDisplay, null, null, null,
                approvedKnownBugs, "value mismatch: old=" + oldDisplay + ", new=" + newDisplay);
    }

    private Decision matchExpected(ManifestModel.CaseSpec spec,
                                   ManifestModel.ColumnSchema column,
                                   String key,
                                   String oldDisplay,
                                   String newDisplay,
                                   List<ManifestModel.ApprovedKnownBug> approvedKnownBugs,
                                   String absDelta,
                                   String relDelta) {
        ManifestModel.ExpectedDiff expected = findExpected(spec, column.name(), key, oldDisplay, newDisplay);
        if (expected == null) {
            return null;
        }
        boolean approved = isApproved(approvedKnownBugs, spec.caseId(), expected, column.name(), key);
        if (approved) {
            return Decision.known(new Diff(
                    KNOWN_LEGACY_BUG_FIX, column.name(), key, oldDisplay, newDisplay,
                    absDelta, relDelta, null, "expectedDiff", expected.ticket(),
                    expected.reason() == null ? "approved known legacy bug fix" : expected.reason()));
        }
        return Decision.unapprovedKnown(new Diff(
                BLOCKER, column.name(), key, oldDisplay, newDisplay, absDelta, relDelta, null,
                "expectedDiff", expected.ticket(),
                "unapproved known legacy bug fix (ticket=" + expected.ticket() + ")"));
    }

    private Decision resolveExpected(ManifestModel.CaseSpec spec,
                                     ManifestModel.ColumnSchema column,
                                     String key,
                                     String oldDisplay,
                                     String newDisplay,
                                     String absDelta,
                                     String relDelta,
                                     String tolerance,
                                     List<ManifestModel.ApprovedKnownBug> approvedKnownBugs,
                                     String blockerReason) {
        ManifestModel.ExpectedDiff expected = findExpected(spec, column.name(), key, oldDisplay, newDisplay);
        if (expected != null) {
            boolean approved = isApproved(approvedKnownBugs, spec.caseId(), expected, column.name(), key);
            if (approved) {
                return Decision.known(new Diff(KNOWN_LEGACY_BUG_FIX, column.name(), key, oldDisplay, newDisplay,
                        absDelta, relDelta, tolerance, "expectedDiff", expected.ticket(),
                        expected.reason() == null ? "approved known legacy bug fix" : expected.reason()));
            }
            return Decision.unapprovedKnown(new Diff(BLOCKER, column.name(), key, oldDisplay, newDisplay,
                    absDelta, relDelta, tolerance, "expectedDiff", expected.ticket(),
                    "unapproved known legacy bug fix (ticket=" + expected.ticket() + ")"));
        }
        return Decision.blocker(new Diff(BLOCKER, column.name(), key, oldDisplay, newDisplay,
                absDelta, relDelta, tolerance, "TOLERANCE", null, blockerReason));
    }

    private ManifestModel.ExpectedDiff findExpected(ManifestModel.CaseSpec spec,
                                                    String column,
                                                    String key,
                                                    String oldDisplay,
                                                    String newDisplay) {
        for (ManifestModel.ExpectedDiff expected : spec.expectedDiffs()) {
            if (expected.level() != null
                    && !KNOWN_LEGACY_BUG_FIX.equalsIgnoreCase(expected.level().trim())) {
                continue;
            }
            if (expected.column() != null && !expected.column().isBlank()
                    && !"*".equals(expected.column()) && !expected.column().equals(column)) {
                continue;
            }
            if (expected.key() != null && !expected.key().isBlank()
                    && !"*".equals(expected.key()) && !expected.key().equals(key)) {
                continue;
            }
            if (expected.oldValue() != null && !expected.oldValue().equals(oldDisplay)) {
                continue;
            }
            if (expected.newValue() != null && !expected.newValue().equals(newDisplay)) {
                continue;
            }
            return expected;
        }
        return null;
    }

    private boolean isApproved(List<ManifestModel.ApprovedKnownBug> approvedKnownBugs,
                               String caseId,
                               ManifestModel.ExpectedDiff expected,
                               String column,
                               String key) {
        if (expected == null || expected.ticket() == null || expected.ticket().isBlank()) {
            return false;
        }
        for (ManifestModel.ApprovedKnownBug approved : approvedKnownBugs) {
            if (approved == null || approved.ticket() == null
                    || !approved.ticket().equals(expected.ticket().trim())) {
                continue;
            }
            if (approved.caseId() != null && !approved.caseId().isBlank()
                    && !"*".equals(approved.caseId()) && !approved.caseId().equals(caseId)) {
                continue;
            }
            if (approved.column() != null && !approved.column().isBlank()
                    && !"*".equals(approved.column()) && !approved.column().equals(column)) {
                continue;
            }
            if (approved.key() != null && !approved.key().isBlank()
                    && !"*".equals(approved.key()) && !approved.key().equals(key)) {
                continue;
            }
            return true;
        }
        return false;
    }

    private enum DecisionKind {
        EQUAL, KNOWN, TAIL, UNAPPROVED_KNOWN, BLOCKER
    }

    private record Decision(DecisionKind kind, Diff diff) {
        static Decision equal() {
            return new Decision(DecisionKind.EQUAL, null);
        }

        static Decision known(Diff diff) {
            return new Decision(DecisionKind.KNOWN, diff);
        }

        static Decision tail(Diff diff) {
            return new Decision(DecisionKind.TAIL, diff);
        }

        static Decision unapprovedKnown(Diff diff) {
            return new Decision(DecisionKind.UNAPPROVED_KNOWN, diff);
        }

        static Decision blocker(Diff diff) {
            return new Decision(DecisionKind.BLOCKER, diff);
        }
    }

    private record ExpectedDecision(ManifestModel.ColumnSchema column, String key, Diff diff) {
    }
}
