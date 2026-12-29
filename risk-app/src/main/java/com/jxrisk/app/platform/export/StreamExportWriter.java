package com.jxrisk.app.platform.export;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Shared streaming export utility for CSV and XLSX (SXSSF) output.
 *
 * <p>CSV cells are protected against formula injection: values starting with
 * {@code =}, {@code +}, {@code -}, {@code @}, {@code \t} or {@code \r} are prefixed with a
 * single quote before RFC-4180 quoting is applied. XLSX cells are always written as plain
 * string cells (never formula cells), so spreadsheet formulas in data cannot execute.</p>
 */
public final class StreamExportWriter {

    public static final String UTF8_BOM = "\uFEFF";

    private static final int DEFAULT_XLSX_WINDOW_ROWS = 100;

    private StreamExportWriter() {
    }

    /**
     * Writes CSV (UTF-8, no BOM) to the stream. The caller owns and closes the stream.
     */
    public static void writeCsv(OutputStream out,
                                List<String> headers,
                                Iterable<? extends List<?>> rows) throws IOException {
        writeCsv(out, headers, rows, false);
    }

    /**
     * Writes CSV (UTF-8) to the stream, optionally prefixed with a UTF-8 BOM for Excel.
     */
    public static void writeCsv(OutputStream out,
                                List<String> headers,
                                Iterable<? extends List<?>> rows,
                                boolean includeBom) throws IOException {
        if (out == null) {
            throw new IllegalArgumentException("out must not be null");
        }
        Writer writer = new BufferedWriter(new OutputStreamWriter(out, StandardCharsets.UTF_8), 8192);
        writeCsv(writer, headers, rows, includeBom);
        writer.flush();
    }

    /**
     * Writes CSV to a character writer. The caller owns and closes the writer.
     */
    public static void writeCsv(Writer writer,
                                List<String> headers,
                                Iterable<? extends List<?>> rows) throws IOException {
        writeCsv(writer, headers, rows, false);
    }

    /**
     * Writes CSV to a character writer, optionally prefixed with a UTF-8 BOM.
     */
    public static void writeCsv(Writer writer,
                                List<String> headers,
                                Iterable<? extends List<?>> rows,
                                boolean includeBom) throws IOException {
        if (writer == null) {
            throw new IllegalArgumentException("writer must not be null");
        }
        if (includeBom) {
            writer.write('\uFEFF');
        }
        if (headers != null && !headers.isEmpty()) {
            writeCsvRow(writer, headers);
        }
        if (rows != null) {
            for (List<?> row : rows) {
                writeCsvRow(writer, row == null ? List.of() : row);
            }
        }
        writer.flush();
    }

    /**
     * Writes an XLSX workbook using {@link SXSSFWorkbook} so large row counts are streamed
     * through a bounded in-memory window. The caller owns and closes the output stream.
     */
    public static void writeXlsx(OutputStream out,
                                 List<String> headers,
                                 Iterable<? extends List<?>> rows) throws IOException {
        writeXlsx(out, "Sheet1", headers, rows);
    }

    /**
     * Writes an XLSX workbook using {@link SXSSFWorkbook} with the given sheet name.
     */
    public static void writeXlsx(OutputStream out,
                                 String sheetName,
                                 List<String> headers,
                                 Iterable<? extends List<?>> rows) throws IOException {
        if (out == null) {
            throw new IllegalArgumentException("out must not be null");
        }
        SXSSFWorkbook workbook = new SXSSFWorkbook(DEFAULT_XLSX_WINDOW_ROWS);
        try {
            workbook.setCompressTempFiles(true);
            Sheet sheet = workbook.createSheet(sanitizeSheetName(sheetName));
            int rowIndex = 0;
            if (headers != null && !headers.isEmpty()) {
                Row headerRow = sheet.createRow(rowIndex++);
                for (int i = 0; i < headers.size(); i++) {
                    setTextCell(headerRow, i, headers.get(i));
                }
            }
            if (rows != null) {
                for (List<?> rowValues : rows) {
                    Row row = sheet.createRow(rowIndex++);
                    if (rowValues == null) {
                        continue;
                    }
                    for (int i = 0; i < rowValues.size(); i++) {
                        setTextCell(row, i, rowValues.get(i));
                    }
                }
            }
            workbook.write(out);
            out.flush();
        } finally {
            try {
                workbook.close();
            } finally {
                workbook.dispose();
            }
        }
    }

    /**
     * Returns the CSV-safe cell text for a raw value, adding a leading single quote when the
     * value starts with a formula-injection trigger character.
     */
    public static String sanitizeCsvCell(Object value) {
        String text = formatValue(value);
        if (!text.isEmpty() && isDangerousPrefix(text.charAt(0))) {
            return "'" + text;
        }
        return text;
    }

    private static void writeCsvRow(Writer writer, List<?> cells) throws IOException {
        for (int i = 0; i < cells.size(); i++) {
            if (i > 0) {
                writer.write(',');
            }
            writer.write(escapeCsvCell(cells.get(i)));
        }
        writer.write("\r\n");
    }

    static String escapeCsvCell(Object value) {
        String text = sanitizeCsvCell(value);
        if (!needsQuoting(text)) {
            return text;
        }
        StringBuilder quoted = new StringBuilder(text.length() + 4);
        quoted.append('"');
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '"') {
                quoted.append('"');
            }
            quoted.append(c);
        }
        return quoted.append('"').toString();
    }

    private static boolean isDangerousPrefix(char first) {
        return first == '=' || first == '+' || first == '-' || first == '@'
                || first == '\t' || first == '\r';
    }

    private static boolean needsQuoting(String text) {
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == ',' || c == '"' || c == '\r' || c == '\n') {
                return true;
            }
        }
        return false;
    }

    private static String formatValue(Object value) {
        if (value == null) {
            return "";
        }
        if (value instanceof BigDecimal decimal) {
            return decimal.toPlainString();
        }
        if (value instanceof Enum<?> enumValue) {
            return enumValue.name();
        }
        return String.valueOf(value);
    }

    private static void setTextCell(Row row, int column, Object value) {
        Cell cell = row.createCell(column);
        // Always write plain string cells; never set a formula so XLSX is immune to formula injection.
        cell.setCellValue(formatValue(value));
    }

    private static String sanitizeSheetName(String sheetName) {
        if (sheetName == null || sheetName.isBlank()) {
            return "Sheet1";
        }
        String cleaned = sheetName.replaceAll("[\\\\/?*\\[\\]:]", "_");
        return cleaned.length() > 31 ? cleaned.substring(0, 31) : cleaned;
    }
}
