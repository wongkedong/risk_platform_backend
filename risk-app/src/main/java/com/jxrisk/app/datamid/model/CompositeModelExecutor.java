package com.jxrisk.app.datamid.model;

import com.jxdatamid.spi.model.ExecutionContext;
import com.jxdatamid.spi.model.TabularResult;
import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.ext.api.ErrorCode;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * SQL composite model execution engine: recursively resolves child models with DFS cycle detection
 * (MODEL_CYCLE_DETECTED / 20004), executes unit children and joins them using metadata JoinEdge definitions.
 */
@Component
public class CompositeModelExecutor {

    private final MetadataRepository metadataRepository;
    private final SqlUnitModelExecutor unitModelExecutor;

    public CompositeModelExecutor(MetadataRepository metadataRepository, SqlUnitModelExecutor unitModelExecutor) {
        this.metadataRepository = metadataRepository;
        this.unitModelExecutor = unitModelExecutor;
    }

    public TabularResult execute(String modelCode, ExecutionContext context, List<String> selectedFields,
                                 int offset, int pageSize) {
        validateNoCycles(modelCode);
        return executeInternal(modelCode, context, offset, pageSize);
    }

    /**
     * DFS cycle detection over composite references (via jxd_dmdubbo_field.SINGLE_MODEL_CODE).
     */
    public void validateNoCycles(String modelCode) {
        if (modelCode == null || modelCode.isBlank()) {
            throw new PlatformException(ErrorCode.MODEL_NOT_FOUND, "模型编码不能为空");
        }
        dfs(modelCode, new LinkedHashSet<>(), new LinkedHashSet<>());
    }

    private void dfs(String code, Set<String> visiting, Set<String> visited) {
        if (visited.contains(code)) {
            return;
        }
        if (!visiting.add(code)) {
            List<String> path = new ArrayList<>(visiting);
            path.add(code);
            throw new PlatformException(ErrorCode.MODEL_CYCLE_DETECTED,
                    "模型循环引用: " + String.join(" -> ", path));
        }
        Optional<MetadataRepository.CompositeModelMeta> composite = metadataRepository.findCompositeModel(code);
        if (composite.isPresent()) {
            for (String child : childModelCodes(composite.get())) {
                dfs(child, visiting, visited);
            }
        }
        visiting.remove(code);
        visited.add(code);
    }

    private TabularResult executeInternal(String modelCode, ExecutionContext context, int offset, int pageSize) {
        MetadataRepository.CompositeModelMeta composite = metadataRepository.findCompositeModel(modelCode)
                .orElseThrow(() -> new PlatformException(ErrorCode.MODEL_NOT_FOUND, "复合模型不存在: " + modelCode));
        List<String> childCodes = childModelCodes(composite);
        if (childCodes.isEmpty()) {
            throw new PlatformException(ErrorCode.MODEL_NOT_FOUND, "复合模型未定义子模型: " + modelCode);
        }

        Map<String, TabularResult> childResults = new LinkedHashMap<>();
        Map<String, String> aliasToCode = new LinkedHashMap<>();
        for (String childCode : childCodes) {
            TabularResult result;
            Optional<MetadataRepository.SingleModelMeta> single = metadataRepository.findSingleModel(childCode);
            if (single.isPresent()) {
                result = unitModelExecutor.execute(childCode, context, List.of(), offset, pageSize);
                aliasToCode.put(childCode.toLowerCase(Locale.ROOT), childCode);
                if (single.get().modelName() != null) {
                    aliasToCode.putIfAbsent(single.get().modelName().toLowerCase(Locale.ROOT), childCode);
                }
            } else {
                Optional<MetadataRepository.CompositeModelMeta> childComposite = metadataRepository.findCompositeModel(childCode);
                if (childComposite.isEmpty()) {
                    throw new PlatformException(ErrorCode.MODEL_NOT_FOUND, "子模型不存在: " + childCode);
                }
                result = executeInternal(childCode, context, offset, pageSize);
                aliasToCode.put(childCode.toLowerCase(Locale.ROOT), childCode);
                if (childComposite.get().modelName() != null) {
                    aliasToCode.putIfAbsent(childComposite.get().modelName().toLowerCase(Locale.ROOT), childCode);
                }
            }
            childResults.put(childCode, result);
        }

        TabularResult merged;
        if (childCodes.size() == 1) {
            merged = childResults.get(childCodes.get(0));
        } else {
            merged = joinChildren(childCodes, childResults, composite.joins(), aliasToCode);
        }
        return projectComposite(merged, composite);
    }

    private static List<String> childModelCodes(MetadataRepository.CompositeModelMeta composite) {
        Set<String> codes = new LinkedHashSet<>();
        for (MetadataRepository.CompositeFieldMeta field : composite.fields()) {
            if (field.singleModelCode() != null && !field.singleModelCode().isBlank()) {
                codes.add(field.singleModelCode().trim());
            }
        }
        return List.copyOf(codes);
    }

    private TabularResult joinChildren(List<String> childCodes, Map<String, TabularResult> results,
                                       List<MetadataRepository.JoinEdge> joins, Map<String, String> aliasToCode) {
        String first = childCodes.get(0);
        TabularResult acc = results.get(first);
        Set<String> joined = new LinkedHashSet<>();
        joined.add(first);

        for (MetadataRepository.JoinEdge edge : joins) {
            String leftCode = resolveAlias(edge.indexInfo(), aliasToCode);
            String rightCode = resolveAlias(edge.indexInfo2(), aliasToCode);
            if (leftCode == null || rightCode == null || leftCode.equals(rightCode)) {
                continue;
            }
            if (joined.contains(leftCode) && !joined.contains(rightCode)) {
                acc = joinTwo(acc, edge.appJoinKey(), results.get(rightCode), rightCode, edge.appJoinKey2(),
                        edge.joinType(), rightCode);
                joined.add(rightCode);
            } else if (joined.contains(rightCode) && !joined.contains(leftCode)) {
                String swappedType = swapJoinType(edge.joinType());
                acc = joinTwo(acc, edge.appJoinKey2(), results.get(leftCode), leftCode, edge.appJoinKey(),
                        swappedType, leftCode);
                joined.add(leftCode);
            }
        }

        for (String code : childCodes) {
            if (!joined.contains(code)) {
                TabularResult other = results.get(code);
                List<String> commonKeys = commonColumns(acc, other);
                acc = joinTwo(acc, commonKeys, other, code, commonKeys,
                        commonKeys.isEmpty() ? "cross" : "inner", code);
                joined.add(code);
            }
        }
        return acc;
    }

    private static String resolveAlias(String token, Map<String, String> aliasToCode) {
        if (token == null || token.isBlank()) {
            return null;
        }
        return aliasToCode.get(token.trim().toLowerCase(Locale.ROOT));
    }

    private static String swapJoinType(String joinType) {
        if (joinType == null) {
            return "inner";
        }
        String lower = joinType.trim().toLowerCase(Locale.ROOT);
        if (lower.contains("left")) {
            return "right";
        }
        if (lower.contains("right")) {
            return "left";
        }
        return lower;
    }

    private TabularResult joinTwo(TabularResult left, List<String> leftKeys,
                                  TabularResult right, String rightAlias,
                                  List<String> rightKeys, String joinType, String rightPrefix) {
        String type = joinType == null ? "inner" : joinType.trim().toLowerCase(Locale.ROOT);
        boolean leftJoin = type.contains("left");
        boolean rightJoin = type.contains("right");
        boolean fullJoin = type.contains("full");
        boolean cross = type.contains("cross") || leftKeys == null || leftKeys.isEmpty()
                || rightKeys == null || rightKeys.isEmpty() || leftKeys.size() != rightKeys.size();

        // build output columns (rename colliding right columns)
        List<TabularResult.ColumnMeta> outColumns = new ArrayList<>(left.columns());
        Set<String> leftColNames = new LinkedHashSet<>();
        for (TabularResult.ColumnMeta c : left.columns()) {
            leftColNames.add(c.name().toLowerCase(Locale.ROOT));
        }
        Map<String, String> rightColumnRename = new LinkedHashMap<>();
        for (TabularResult.ColumnMeta rc : right.columns()) {
            String outName = rc.name();
            if (leftColNames.contains(rc.name().toLowerCase(Locale.ROOT))) {
                outName = rightPrefix + "." + rc.name();
            }
            rightColumnRename.put(rc.name(), outName);
            outColumns.add(new TabularResult.ColumnMeta(
                    outName, rc.label(), rc.typeName(), rc.nullable(),
                    rc.precision(), rc.scale(), rc.length(), rc.comment()));
        }
        List<Map<String, Object>> outRows = new ArrayList<>();
        boolean[] rightMatched = new boolean[right.rows().size()];
        for (Map<String, Object> leftRow : left.rows()) {
            boolean matched = false;
            for (int r = 0; r < right.rows().size(); r++) {
                Map<String, Object> rightRow = right.rows().get(r);
                if (cross || keysMatch(leftRow, leftKeys, rightRow, rightKeys)) {
                    matched = true;
                    rightMatched[r] = true;
                    outRows.add(mergeRow(leftRow, right.columns(), rightColumnRename, rightRow));
                    if (cross) {
                        // cross join matches every pair; handled naturally
                    }
                }
            }
            if (!matched && (leftJoin || fullJoin)) {
                outRows.add(mergeRow(leftRow, right.columns(), rightColumnRename, Map.of()));
            }
        }
        if (rightJoin || fullJoin) {
            for (int r = 0; r < right.rows().size(); r++) {
                if (!rightMatched[r]) {
                    outRows.add(mergeRow(Map.of(), left.columns(), Map.of(), right.rows().get(r), rightColumnRename));
                }
            }
        }
        return new TabularResult(outColumns, outRows, outRows.size(), false, Map.of());
    }

    private static boolean keysMatch(Map<String, Object> leftRow, List<String> leftKeys,
                                     Map<String, Object> rightRow, List<String> rightKeys) {
        for (int i = 0; i < leftKeys.size(); i++) {
            Object lv = valueOf(leftRow, leftKeys.get(i));
            Object rv = valueOf(rightRow, rightKeys.get(i));
            if (lv == null || rv == null) {
                if (lv != rv) {
                    return false;
                }
            } else if (!String.valueOf(lv).equals(String.valueOf(rv))) {
                return false;
            }
        }
        return true;
    }

    private static Object valueOf(Map<String, Object> row, String column) {
        if (row == null || column == null) {
            return null;
        }
        if (row.containsKey(column)) {
            return row.get(column);
        }
        String shortName = column.contains(".") ? column.substring(column.lastIndexOf('.') + 1) : column;
        for (Map.Entry<String, Object> entry : row.entrySet()) {
            if (shortName.equalsIgnoreCase(entry.getKey())) {
                return entry.getValue();
            }
        }
        return null;
    }

    private static Map<String, Object> mergeRow(Map<String, Object> leftRow,
                                                List<TabularResult.ColumnMeta> rightCols,
                                                Map<String, String> rightRename,
                                                Map<String, Object> rightRow) {
        return mergeRow(leftRow, List.of(), Map.of(), rightRow, rightRename);
    }

    private static Map<String, Object> mergeRow(Map<String, Object> leftRow,
                                                List<TabularResult.ColumnMeta> leftCols,
                                                Map<String, String> leftRename,
                                                Map<String, Object> rightRow,
                                                Map<String, String> rightRename) {
        Map<String, Object> merged = new LinkedHashMap<>();
        if (leftRow != null) {
            merged.putAll(leftRow);
        }
        if (rightRow != null) {
            for (Map.Entry<String, Object> entry : rightRow.entrySet()) {
                String key = rightRename.getOrDefault(entry.getKey(), entry.getKey());
                merged.putIfAbsent(key, entry.getValue());
            }
        }
        return merged;
    }

    private static List<String> commonColumns(TabularResult left, TabularResult right) {
        Set<String> leftNames = new LinkedHashSet<>();
        for (TabularResult.ColumnMeta c : left.columns()) {
            leftNames.add(c.name().toLowerCase(Locale.ROOT));
        }
        List<String> common = new ArrayList<>();
        for (TabularResult.ColumnMeta c : right.columns()) {
            if (leftNames.contains(c.name().toLowerCase(Locale.ROOT))) {
                common.add(c.name());
            }
        }
        return common;
    }

    private TabularResult projectComposite(TabularResult source, MetadataRepository.CompositeModelMeta composite) {
        List<MetadataRepository.CompositeFieldMeta> fields = composite.fields();
        if (fields.isEmpty() || source.columns().isEmpty()) {
            return source;
        }
        List<ProjectedField> projected = new ArrayList<>();
        for (MetadataRepository.CompositeFieldMeta field : fields) {
            String sourceColumn = resolveSourceColumn(source, field);
            if (sourceColumn == null) {
                continue;
            }
            String outName = firstNonBlank(field.alias(), shortName(field.key()), sourceColumn);
            String label = firstNonBlank(field.label(), field.alias(), field.key(), sourceColumn);
            TabularResult.ColumnMeta srccol = findColumn(source, sourceColumn);
            projected.add(new ProjectedField(outName, label, sourceColumn, srccol, field));
        }
        if (projected.isEmpty()) {
            return source;
        }
        List<TabularResult.ColumnMeta> outCols = new ArrayList<>();
        for (ProjectedField pf : projected) {
            String typeName = pf.field.type() != null && !pf.field.type().isBlank()
                    ? pf.field.type()
                    : (pf.sourceMeta.typeName() == null ? "UNKNOWN" : pf.sourceMeta.typeName());
            outCols.add(new TabularResult.ColumnMeta(
                    pf.outName, pf.label, typeName, pf.sourceMeta.nullable(),
                    pf.sourceMeta.precision(), pf.sourceMeta.scale(), pf.sourceMeta.length(),
                    pf.field.desc() != null ? pf.field.desc() : pf.sourceMeta.comment()));
        }
        List<Map<String, Object>> outRows = new ArrayList<>();
        for (Map<String, Object> row : source.rows()) {
            Map<String, Object> out = new LinkedHashMap<>();
            for (ProjectedField pf : projected) {
                out.put(pf.outName, valueOf(row, pf.sourceColumn));
            }
            outRows.add(out);
        }
        return new TabularResult(outCols, outRows, outRows.size(), false, source.metrics());
    }

    private static String resolveSourceColumn(TabularResult source, MetadataRepository.CompositeFieldMeta field) {
        List<String> candidates = new ArrayList<>();
        if (field.key() != null && !field.key().isBlank()) {
            candidates.add(field.key().trim());
            if (field.key().contains(".")) {
                candidates.add(field.key().substring(field.key().lastIndexOf('.') + 1));
            }
        }
        if (field.singleModelCode() != null && field.key() != null) {
            candidates.add(field.singleModelCode().trim() + "." + field.key().trim());
        }
        if (field.alias() != null && !field.alias().isBlank()) {
            candidates.add(field.alias().trim());
        }
        for (String candidate : candidates) {
            for (TabularResult.ColumnMeta column : source.columns()) {
                if (column.name().equalsIgnoreCase(candidate)) {
                    return column.name();
                }
            }
        }
        return null;
    }

    private static TabularResult.ColumnMeta findColumn(TabularResult source, String name) {
        for (TabularResult.ColumnMeta column : source.columns()) {
            if (column.name().equalsIgnoreCase(name)) {
                return column;
            }
        }
        return source.columns().get(0);
    }

    private static String shortName(String key) {
        if (key == null) {
            return null;
        }
        int dot = key.lastIndexOf('.');
        return dot >= 0 ? key.substring(dot + 1) : key;
    }

    private static String firstNonBlank(String... values) {
        if (values != null) {
            for (String value : values) {
                if (value != null && !value.isBlank()) {
                    return value;
                }
            }
        }
        return "";
    }

    private record ProjectedField(String outName, String label, String sourceColumn,
                                  TabularResult.ColumnMeta sourceMeta,
                                  MetadataRepository.CompositeFieldMeta field) {
    }
}
