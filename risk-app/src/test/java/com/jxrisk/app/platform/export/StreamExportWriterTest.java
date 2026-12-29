package com.jxrisk.app.platform.export;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class StreamExportWriterTest {

    @Test
    void t3a_1_01_csvEscapesFormulaInjectionPrefixes() throws Exception {
        List<String> headers = List.of("label", "value");
        List<List<Object>> rows = List.of(
                List.of("=SUM(A1:A2)", "safe"),
                List.of("+123", "safe"),
                List.of("-cmd", "safe"),
                List.of("@foo", "safe"),
                List.of("\tTabbed", "safe"),
                Arrays.asList("normal,with,comma", null));

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        StreamExportWriter.writeCsv(out, headers, rows);

        String csv = out.toString(StandardCharsets.UTF_8);
        List<String> lines = csv.lines().toList();
        assertThat(lines).containsExactly(
                "label,value",
                "'=SUM(A1:A2),safe",
                "'+123,safe",
                "'-cmd,safe",
                "'@foo,safe",
                "'\tTabbed,safe",
                "\"normal,with,comma\",");

        List<List<Object>> crRows = List.of(List.of("\rCR", "safe"));
        ByteArrayOutputStream crOut = new ByteArrayOutputStream();
        StreamExportWriter.writeCsv(crOut, List.of("label", "value"), crRows);
        assertThat(crOut.toString(StandardCharsets.UTF_8)).contains("\"'\rCR\",safe");
    }

    @Test
    void csvSanitizerLeavesSafeValuesUntouched() {
        assertThat(StreamExportWriter.sanitizeCsvCell("plain text")).isEqualTo("plain text");
        assertThat(StreamExportWriter.sanitizeCsvCell(123)).isEqualTo("123");
        assertThat(StreamExportWriter.sanitizeCsvCell(null)).isEmpty();
        assertThat(StreamExportWriter.sanitizeCsvCell("'already-safe")).isEqualTo("'already-safe");
    }

    @Test
    void csvSupportsUtf8Bom() throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        StreamExportWriter.writeCsv(out, List.of("名称"), List.of(List.of("组合A")), true);
        String csv = out.toString(StandardCharsets.UTF_8);
        assertThat(csv).startsWith(StreamExportWriter.UTF8_BOM);
        assertThat(csv).contains("名称");
        assertThat(csv).contains("组合A");
    }

    @Test
    void xlsxStreamsPlainStringCellsWithoutFormulas() throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        StreamExportWriter.writeXlsx(out, "Portfolios",
                List.of("code", "value"),
                List.of(
                        List.of("P001", "=SUM(A1:A2)"),
                        List.of("P002", "+123")));

        byte[] bytes = out.toByteArray();
        assertThat(bytes.length).isGreaterThan(100);
        assertThat(bytes[0]).isEqualTo((byte) 'P');
        assertThat(bytes[1]).isEqualTo((byte) 'K');

        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            Sheet sheet = workbook.getSheet("Portfolios");
            assertThat(sheet).isNotNull();
            Row header = sheet.getRow(0);
            assertThat(header.getCell(0).getStringCellValue()).isEqualTo("code");
            assertThat(header.getCell(1).getStringCellValue()).isEqualTo("value");
            Row row = sheet.getRow(1);
            assertThat(row.getCell(0).getStringCellValue()).isEqualTo("P001");
            Cell dangerous = row.getCell(1);
            assertThat(dangerous.getCellType()).isEqualTo(CellType.STRING);
            assertThat(dangerous.getStringCellValue()).isEqualTo("=SUM(A1:A2)");
            assertThat(sheet.getRow(2).getCell(1).getStringCellValue()).isEqualTo("+123");
        }
    }
}
