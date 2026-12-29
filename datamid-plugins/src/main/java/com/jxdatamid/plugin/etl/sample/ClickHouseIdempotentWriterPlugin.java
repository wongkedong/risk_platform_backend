package com.jxdatamid.plugin.etl.sample;

import com.jxdatamid.spi.etl.EtlWriterSpi;
import com.jxdatamid.spi.model.DataRecord;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Idempotent ClickHouse sink for sample A.
 * Chunks are first accumulated into the {@code <target>_TMP} buffer; after row-count
 * reconciliation the orchestrator invokes {@link #commitTarget(String)} which merges rows
 * idempotently using the CollapsingMergeTree(_sign) semantics (effective row map keyed by
 * merge keys, skipped existing rows with {@code IS_MODIFY='N'}).
 */
public class ClickHouseIdempotentWriterPlugin implements EtlWriterSpi {

    public static final String WRITER_ID = "clickhouse-idempotent-writer";
    public static final String TMP_SUFFIX = "_TMP";
    public static final List<String> DEFAULT_KEY_COLUMNS = List.of("SEC_ID", "VDATE");

    private final ConcurrentMap<String, TargetState> targets = new ConcurrentHashMap<>();

    @Override
    public String writerId() {
        return WRITER_ID;
    }

    @Override
    public WriteResult writeChunk(WriteChunk chunk) {
        if (chunk == null) {
            return new WriteResult(0L, 0L, false, "chunk must not be null");
        }
        Map<String, Object> options = chunk.options() == null ? Map.of() : chunk.options();
        String target = resolveTarget(chunk.targetRef(), options);
        TargetState state = targets.computeIfAbsent(target, TargetState::new);
        List<String> keyColumns = resolveKeyColumns(options);
        state.configureKeyColumns(keyColumns);
        List<Map<String, Object>> rows = new ArrayList<>(chunk.records().size());
        for (DataRecord record : chunk.records()) {
            if (record == null) {
                continue;
            }
            rows.add(normalizeKeys(record.values()));
        }
        state.appendTmp(rows);
        return new WriteResult(rows.size(), 0L, true, "TMP=" + tmpTableName(target));
    }

    /**
     * Merges the {@code <target>_TMP} rows into the effective target table idempotently.
     *
     * @return number of effective rows after merge
     */
    public int commitTarget(String targetRef) {
        TargetState state = targets.get(normalizeTarget(targetRef));
        if (state == null) {
            return 0;
        }
        return state.commit();
    }

    /**
     * Discards the {@code <target>_TMP} rows without touching the committed target rows.
     */
    public void rollbackTarget(String targetRef) {
        TargetState state = targets.get(normalizeTarget(targetRef));
        if (state != null) {
            state.rollback();
        }
    }

    public int tmpRowCount(String targetRef) {
        TargetState state = targets.get(normalizeTarget(targetRef));
        return state == null ? 0 : state.tmpRowCount();
    }

    public int targetRowCount(String targetRef) {
        TargetState state = targets.get(normalizeTarget(targetRef));
        return state == null ? 0 : state.targetRowCount();
    }

    public int committedRowCount(String targetRef) {
        return targetRowCount(targetRef);
    }

    public List<Map<String, Object>> rowsFor(String targetRef) {
        TargetState state = targets.get(normalizeTarget(targetRef));
        return state == null ? List.of() : state.snapshot();
    }

    public List<Map<String, Object>> currentRows(String targetRef) {
        return rowsFor(targetRef);
    }

    public List<Map<String, Object>> snapshot(String targetRef) {
        return rowsFor(targetRef);
    }

    public static String tmpTableName(String targetTable) {
        return normalizeTarget(targetTable) + TMP_SUFFIX;
    }

    public void reset() {
        targets.clear();
    }

    @Override
    public void close() {
        for (TargetState state : targets.values()) {
            state.rollback();
        }
    }

    private static String resolveTarget(String targetRef, Map<String, Object> options) {
        Object optionTarget = options.get("targetTable");
        if (optionTarget instanceof String text && !text.isBlank()) {
            return normalizeTarget(text);
        }
        return normalizeTarget(targetRef);
    }

    private static String normalizeTarget(String targetRef) {
        if (targetRef == null || targetRef.isBlank()) {
            return DwdAstInfoProcessorPlugin.TARGET_TABLE;
        }
        String value = targetRef.trim();
        String upper = value.toUpperCase(Locale.ROOT);
        if (upper.endsWith(TMP_SUFFIX)) {
            value = value.substring(0, value.length() - TMP_SUFFIX.length());
        }
        return value.toLowerCase(Locale.ROOT);
    }

    private static List<String> resolveKeyColumns(Map<String, Object> options) {
        Object configured = options.get("keyColumns");
        if (configured == null) {
            configured = options.get("mergeKeys");
        }
        if (configured instanceof Collection<?> collection && !collection.isEmpty()) {
            List<String> keys = new ArrayList<>();
            for (Object item : collection) {
                if (item != null && !String.valueOf(item).isBlank()) {
                    keys.add(String.valueOf(item).trim().toUpperCase(Locale.ROOT));
                }
            }
            if (!keys.isEmpty()) {
                return keys;
            }
        }
        if (configured instanceof String csv && !csv.isBlank()) {
            List<String> keys = new ArrayList<>();
            for (String part : csv.split(",")) {
                if (!part.isBlank()) {
                    keys.add(part.trim().toUpperCase(Locale.ROOT));
                }
            }
            if (!keys.isEmpty()) {
                return keys;
            }
        }
        return DEFAULT_KEY_COLUMNS;
    }

    private static Map<String, Object> normalizeKeys(Map<String, Object> source) {
        Map<String, Object> copy = new LinkedHashMap<>();
        if (source == null) {
            return copy;
        }
        for (Map.Entry<String, Object> entry : source.entrySet()) {
            if (entry.getKey() == null) {
                continue;
            }
            String key = entry.getKey().trim();
            String normalized = "_sign".equalsIgnoreCase(key) ? "_sign" : key.toUpperCase(Locale.ROOT);
            copy.put(normalized, entry.getValue());
        }
        return copy;
    }

    private static final class TargetState {

        private final String target;
        private final List<Map<String, Object>> tmpRows = new ArrayList<>();
        private final Map<String, Map<String, Object>> effectiveRows = new LinkedHashMap<>();
        private List<String> keyColumns = DEFAULT_KEY_COLUMNS;

        private TargetState(String target) {
            this.target = target;
        }

        synchronized void configureKeyColumns(List<String> keys) {
            if (keys != null && !keys.isEmpty()) {
                this.keyColumns = List.copyOf(keys);
            }
        }

        synchronized void appendTmp(List<Map<String, Object>> rows) {
            tmpRows.addAll(rows);
        }

        synchronized int tmpRowCount() {
            return tmpRows.size();
        }

        synchronized int targetRowCount() {
            return effectiveRows.size();
        }

        synchronized int commit() {
            for (Map<String, Object> tmpRow : tmpRows) {
                String key = mergeKey(tmpRow, keyColumns);
                Map<String, Object> existing = effectiveRows.get(key);
                if (existing != null && "N".equalsIgnoreCase(String.valueOf(existing.get("IS_MODIFY")))) {
                    continue;
                }
                Map<String, Object> collapsed = new LinkedHashMap<>(tmpRow);
                collapsed.put("_sign", 1);
                effectiveRows.put(key, Collections.unmodifiableMap(collapsed));
            }
            tmpRows.clear();
            return effectiveRows.size();
        }

        synchronized void rollback() {
            tmpRows.clear();
        }

        synchronized List<Map<String, Object>> snapshot() {
            List<Map<String, Object>> copy = new ArrayList<>(effectiveRows.size());
            for (Map<String, Object> row : effectiveRows.values()) {
                copy.add(Collections.unmodifiableMap(new LinkedHashMap<>(row)));
            }
            return Collections.unmodifiableList(copy);
        }

        private static String mergeKey(Map<String, Object> row, List<String> keys) {
            StringBuilder key = new StringBuilder();
            for (String column : keys) {
                Object value = row.get(column);
                String text = value == null ? "" : String.valueOf(value);
                key.append(text).append('\u0001');
            }
            return key.toString();
        }

        @Override
        public String toString() {
            return "TargetState{" + target + ", tmp=" + tmpRows.size()
                    + ", effective=" + effectiveRows.size() + '}';
        }
    }
}
