package com.jxrisk.app.features.integration.portimport;

import com.jxrisk.app.features.masterdata.portfolio.PortfolioService;
import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.app.platform.event.DomainEventPublisher;
import com.jxrisk.app.platform.export.StreamExportWriter;
import com.jxrisk.ext.api.DomainEvent;
import com.jxrisk.ext.api.ErrorCode;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.FormulaEvaluator;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Product basic information import. Parses and validates the uploaded Excel row by row
 * and, only when every row is valid, persists through the public
 * {@link PortfolioService} command (never writing {@code dwd_ptl_info} directly).
 * Publishes {@code MASTERDATA_IMPORT_COMPLETED} after commit.
 */
@Service
@ConditionalOnProperty(name = "features.integration.enabled", havingValue = "true", matchIfMissing = true)
public class PortfolioImportService {

    public static final String EVENT_IMPORT_COMPLETED = "MASTERDATA_IMPORT_COMPLETED";
    public static final String TENANT_ID = "default";

    public static final List<String> TEMPLATE_HEADERS = List.of(
            "产品代码", "产品名称", "产品类型", "投资类型", "币种", "风险等级",
            "基金经理", "成立日期", "到期日期", "代销机构", "销售区域", "初始净资产");

    private static final List<String> REQUIRED_FIELDS = List.of("PORT_ID", "PORT_NAME", "START_DATE");
    private static final List<String> IMPORT_TABLES = List.of(
            "dwd_ptl_info", "tag_ptl_info", "dwd_ptl_open_plan");
    private static final List<DateTimeFormatter> DATE_FORMATS = List.of(
            DateTimeFormatter.ISO_LOCAL_DATE,
            DateTimeFormatter.ofPattern("yyyy/M/d"),
            DateTimeFormatter.ofPattern("yyyy.MM.dd"),
            DateTimeFormatter.ofPattern("yyyyMMdd"));

    private static final Map<String, String> HEADER_TO_FIELD = buildHeaderMapping();

    private final PortfolioService portfolioService;
    private final DomainEventPublisher domainEventPublisher;
    private final long maxFileSizeBytes;

    public PortfolioImportService(PortfolioService portfolioService,
                                  DomainEventPublisher domainEventPublisher,
                                  @Value("${features.integration.import.max-file-size-bytes:10485760}")
                                  long maxFileSizeBytes) {
        this.portfolioService = portfolioService;
        this.domainEventPublisher = domainEventPublisher;
        this.maxFileSizeBytes = maxFileSizeBytes > 0 ? maxFileSizeBytes : 10L * 1024L * 1024L;
    }

    public byte[] buildTemplate() {
        List<List<Object>> sampleRows = List.of(List.of(
                "PTL_DEMO", "示例组合", "专户", "固收", "CNY", "PR2",
                "alice", "2026-12-29", "2029-12-29", "机构A,机构B", "上海", "1000000.00"));
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            StreamExportWriter.writeXlsx(out, "产品基本信息导入模板",
                    new ArrayList<>(TEMPLATE_HEADERS), sampleRows);
        } catch (IOException ex) {
            throw new PlatformException(ErrorCode.SYSTEM_ERROR, "生成导入模板失败: " + ex.getMessage(), ex);
        }
        return out.toByteArray();
    }

    @Transactional
    public ImportResult importPortfolios(InputStream inputStream,
                                         String originalFilename,
                                         long fileSize,
                                         String operator) {
        validateFile(inputStream, originalFilename, fileSize);
        byte[] content;
        try {
            content = inputStream.readAllBytes();
        } catch (IOException ex) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "读取上传文件失败: " + ex.getMessage());
        }
        if (content.length == 0) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "上传文件不能为空");
        }
        if (content.length > maxFileSizeBytes) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER,
                    "文件大小超过上限(" + (maxFileSizeBytes / (1024 * 1024)) + "MB)");
        }

        ParsedSheet parsed = parseSheet(content);
        List<ImportError> errors = new ArrayList<>(parsed.headerErrors());
        List<ImportRow> validRows = new ArrayList<>();
        Set<String> seenPortIds = new LinkedHashSet<>();
        int dataRows = 0;

        for (ImportRow row : parsed.rows()) {
            dataRows++;
            RowValidation validation = validateRow(row, seenPortIds);
            if (!validation.errors().isEmpty()) {
                errors.addAll(validation.errors());
            } else {
                validRows.add(validation.normalizedRow());
            }
        }
        if (dataRows == 0 && errors.isEmpty()) {
            errors.add(new ImportError(2, "FILE", "导入文件没有数据行"));
        }
        if (!errors.isEmpty()) {
            return new ImportResult(false, dataRows, 0, dataRows, List.of(), List.copyOf(errors));
        }

        List<String> importedPortIds = new ArrayList<>(validRows.size());
        Set<String> bizDates = new LinkedHashSet<>();
        List<Integer> rowNos = new ArrayList<>();
        for (ImportRow row : validRows) {
            PortfolioService.PortfolioRequest request = new PortfolioService.PortfolioRequest(
                    row.value("PORT_ID"),
                    row.value("PORT_NAME"),
                    null,
                    row.value("CCY"),
                    row.value("INVEST_TYPE"),
                    row.value("PORT_TYPE"),
                    row.value("MANAGERS"),
                    row.value("RISK_LEVEL"),
                    null,
                    null,
                    row.startDate(),
                    row.endDate(),
                    splitList(row.value("AGENCY")),
                    splitList(row.value("SALEAREA")),
                    List.of(),
                    row.initNetAsset(),
                    null, null, null, null,
                    null, null, null, null,
                    null, null, null, null,
                    null, null, null, null);
            portfolioService.createPortfolio(request, operator);
            importedPortIds.add(row.value("PORT_ID"));
            rowNos.add(row.rowNo());
            bizDates.add(row.startDate().toString());
        }

        publishImportCompleted(operator, importedPortIds, rowNos, bizDates);
        return new ImportResult(true, dataRows, importedPortIds.size(), 0,
                List.copyOf(importedPortIds), List.of());
    }

    private void validateFile(InputStream inputStream, String originalFilename, long fileSize) {
        if (inputStream == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "上传文件不能为空");
        }
        String lowerName = originalFilename == null ? "" : originalFilename.toLowerCase(Locale.ROOT);
        if (!lowerName.endsWith(".xlsx") && !lowerName.endsWith(".xls")) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "仅支持 .xlsx 或 .xls 格式的 Excel 文件");
        }
        if (fileSize > maxFileSizeBytes) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER,
                    "文件大小超过上限(" + (maxFileSizeBytes / (1024 * 1024)) + "MB)");
        }
    }

    private ParsedSheet parseSheet(byte[] content) {
        try (Workbook workbook = WorkbookFactory.create(new ByteArrayInputStream(content))) {
            if (workbook.getNumberOfSheets() == 0) {
                return new ParsedSheet(List.of(), List.of(new ImportError(1, "SHEET", "Excel 文件没有工作表")));
            }
            Sheet sheet = workbook.getSheetAt(0);
            DataFormatter formatter = new DataFormatter();
            FormulaEvaluator evaluator = workbook.getCreationHelper().createFormulaEvaluator();
            Row headerRow = sheet.getRow(sheet.getFirstRowNum());
            if (headerRow == null) {
                return new ParsedSheet(List.of(), List.of(new ImportError(1, "HEADER", "缺少表头行")));
            }
            Map<Integer, String> columnFields = new LinkedHashMap<>();
            Set<String> presentFields = new LinkedHashSet<>();
            for (Cell cell : headerRow) {
                String header = normalizeHeader(cellText(cell, formatter, evaluator));
                String field = HEADER_TO_FIELD.get(header);
                if (field != null) {
                    columnFields.put(cell.getColumnIndex(), field);
                    presentFields.add(field);
                }
            }
            List<ImportError> headerErrors = new ArrayList<>();
            for (String required : REQUIRED_FIELDS) {
                if (!presentFields.contains(required)) {
                    headerErrors.add(new ImportError(1, required, "缺少必填列: " + displayHeader(required)));
                }
            }
            List<ImportRow> rows = new ArrayList<>();
            for (int rowIndex = headerRow.getRowNum() + 1; rowIndex <= sheet.getLastRowNum(); rowIndex++) {
                Row row = sheet.getRow(rowIndex);
                if (row == null) {
                    continue;
                }
                Map<String, String> values = new LinkedHashMap<>();
                boolean anyValue = false;
                for (Map.Entry<Integer, String> entry : columnFields.entrySet()) {
                    Cell cell = row.getCell(entry.getKey());
                    String text = cellText(cell, formatter, evaluator);
                    if (text != null && !text.isBlank()) {
                        anyValue = true;
                    }
                    values.put(entry.getValue(), text == null ? null : text.trim());
                }
                if (!anyValue) {
                    continue;
                }
                LocalDate excelDate = null;
                if (values.get("START_DATE") != null) {
                    Integer startCol = columnOf(columnFields, "START_DATE");
                    if (startCol != null) {
                        excelDate = readDateCell(row.getCell(startCol));
                    }
                }
                rows.add(new ImportRow(rowIndex + 1, values, excelDate));
            }
            return new ParsedSheet(List.copyOf(rows), List.copyOf(headerErrors));
        } catch (PlatformException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "Excel 解析失败: " + ex.getMessage());
        }
    }

    private RowValidation validateRow(ImportRow row, Set<String> seenPortIds) {
        List<ImportError> errors = new ArrayList<>();
        String portId = blankToNull(row.value("PORT_ID"));
        String portName = blankToNull(row.value("PORT_NAME"));
        String startDateText = blankToNull(row.value("START_DATE"));
        if (portId == null) {
            errors.add(new ImportError(row.rowNo(), "PORT_ID", "产品代码必填"));
        } else {
            if (portId.length() > 64) {
                errors.add(new ImportError(row.rowNo(), "PORT_ID", "产品代码长度不能超过 64"));
            }
            if (!seenPortIds.add(portId)) {
                errors.add(new ImportError(row.rowNo(), "PORT_ID", "文件内产品代码重复: " + portId));
            }
        }
        if (portName == null) {
            errors.add(new ImportError(row.rowNo(), "PORT_NAME", "产品名称必填"));
        }
        LocalDate startDate = null;
        if (startDateText == null && row.excelDate() == null) {
            errors.add(new ImportError(row.rowNo(), "START_DATE", "成立日期必填"));
        } else {
            startDate = row.excelDate() != null ? row.excelDate() : parseDate(startDateText);
            if (startDate == null) {
                errors.add(new ImportError(row.rowNo(), "START_DATE",
                        "成立日期格式非法(" + startDateText + ")，应为 yyyy-MM-dd"));
            }
        }
        LocalDate endDate = null;
        String endDateText = blankToNull(row.value("END_DATE"));
        if (endDateText != null) {
            endDate = parseDate(endDateText);
            if (endDate == null) {
                errors.add(new ImportError(row.rowNo(), "END_DATE",
                        "到期日期格式非法(" + endDateText + ")，应为 yyyy-MM-dd"));
            } else if (startDate != null && endDate.isBefore(startDate)) {
                errors.add(new ImportError(row.rowNo(), "END_DATE", "到期日期不能早于成立日期"));
            }
        }
        BigDecimal initNetAsset = null;
        String initNetAssetText = blankToNull(row.value("INIT_NET_ASSET"));
        if (initNetAssetText != null) {
            try {
                initNetAsset = new BigDecimal(initNetAssetText.replace(",", ""));
            } catch (NumberFormatException ex) {
                errors.add(new ImportError(row.rowNo(), "INIT_NET_ASSET",
                        "初始净资产格式非法(" + initNetAssetText + ")"));
            }
        }
        return new RowValidation(errors, new ImportRow(row.rowNo(), row.values(), row.excelDate(),
                startDate, endDate, initNetAsset));
    }

    private void publishImportCompleted(String operator,
                                        List<String> portIds,
                                        List<Integer> rowNos,
                                        Set<String> bizDates) {
        String primaryBizDate = bizDates.isEmpty() ? LocalDate.now().toString() : bizDates.iterator().next();
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("operation", "PORTFOLIO_IMPORT");
        payload.put("operatorId", operator);
        payload.put("importedCount", portIds.size());
        payload.put("portIds", portIds);
        payload.put("rowNos", rowNos);
        payload.put("affectedResources", IMPORT_TABLES);
        payload.put("affectedBizDates", List.copyOf(bizDates.isEmpty()
                ? List.of(primaryBizDate) : bizDates));
        domainEventPublisher.publishAfterCommit(new DomainEvent(
                UUID.randomUUID().toString().replace("-", ""),
                EVENT_IMPORT_COMPLETED,
                "INTEGRATION",
                DomainEvent.STATE_SUCCEEDED,
                TENANT_ID,
                primaryBizDate,
                IMPORT_TABLES,
                IMPORT_TABLES,
                IMPORT_TABLES,
                Instant.now(),
                payload));
    }

    private static Integer columnOf(Map<Integer, String> columnFields, String field) {
        for (Map.Entry<Integer, String> entry : columnFields.entrySet()) {
            if (field.equals(entry.getValue())) {
                return entry.getKey();
            }
        }
        return null;
    }

    private static String cellText(Cell cell, DataFormatter formatter, FormulaEvaluator evaluator) {
        if (cell == null) {
            return null;
        }
        try {
            return formatter.formatCellValue(cell, evaluator);
        } catch (RuntimeException ex) {
            return formatter.formatCellValue(cell);
        }
    }

    private static LocalDate readDateCell(Cell cell) {
        if (cell == null) {
            return null;
        }
        try {
            if (DateUtil.isCellDateFormatted(cell) || cell.getCellType() == org.apache.poi.ss.usermodel.CellType.NUMERIC) {
                if (DateUtil.isCellDateFormatted(cell)) {
                    LocalDateTime dateTime = cell.getLocalDateTimeCellValue();
                    return dateTime == null ? null : dateTime.toLocalDate();
                }
            }
        } catch (RuntimeException ignored) {
            return null;
        }
        return null;
    }

    private static LocalDate parseDate(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        String trimmed = text.trim();
        if (trimmed.length() >= 10 && trimmed.charAt(4) == '-' && trimmed.charAt(7) == '-') {
            trimmed = trimmed.substring(0, 10);
        }
        for (DateTimeFormatter formatter : DATE_FORMATS) {
            try {
                return LocalDate.parse(trimmed, formatter);
            } catch (DateTimeParseException ignored) {
                // try next format
            }
        }
        return null;
    }

    private static List<String> splitList(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        return Arrays.stream(text.split("[,，;；]"))
                .map(String::trim)
                .filter(part -> !part.isEmpty())
                .toList();
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static String normalizeHeader(String header) {
        if (header == null) {
            return "";
        }
        return header.replace("\uFEFF", "").trim().toUpperCase(Locale.ROOT);
    }

    private static String displayHeader(String field) {
        for (Map.Entry<String, String> entry : HEADER_TO_FIELD.entrySet()) {
            if (field.equals(entry.getValue()) && entry.getKey().matches(".*[\\u4e00-\\u9fa5].*")) {
                return entry.getKey();
            }
        }
        return field;
    }

    private static Map<String, String> buildHeaderMapping() {
        Map<String, String> map = new LinkedHashMap<>();
        putHeader(map, "PORT_ID", "产品代码", "PORT_ID");
        putHeader(map, "PORT_NAME", "产品名称", "PORT_NAME");
        putHeader(map, "PORT_TYPE", "产品类型", "PORT_TYPE");
        putHeader(map, "INVEST_TYPE", "投资类型", "INVEST_TYPE");
        putHeader(map, "CCY", "币种", "CCY");
        putHeader(map, "RISK_LEVEL", "风险等级", "RISK_LEVEL");
        putHeader(map, "MANAGERS", "基金经理", "MANAGERS");
        putHeader(map, "START_DATE", "成立日期", "START_DATE");
        putHeader(map, "END_DATE", "到期日期", "END_DATE");
        putHeader(map, "AGENCY", "代销机构", "AGENCY");
        putHeader(map, "SALEAREA", "销售区域", "SALEAREA");
        putHeader(map, "INIT_NET_ASSET", "初始净资产", "INIT_NET_ASSET");
        return java.util.Collections.unmodifiableMap(map);
    }

    private static void putHeader(Map<String, String> map, String field, String... headers) {
        for (String header : headers) {
            map.put(normalizeHeader(header), field);
        }
    }

    public record ImportError(int rowNo, String field, String reason) {
    }

    public record ImportResult(boolean success,
                               int totalRows,
                               int successRows,
                               int failedRows,
                               List<String> importedPortIds,
                               List<ImportError> errors) {
        public ImportResult {
            importedPortIds = importedPortIds == null ? List.of() : List.copyOf(importedPortIds);
            errors = errors == null ? List.of() : List.copyOf(errors);
        }

        public boolean hasErrors() {
            return !errors.isEmpty();
        }
    }

    private record ImportRow(int rowNo,
                             Map<String, String> values,
                             LocalDate excelDate,
                             LocalDate startDate,
                             LocalDate endDate,
                             BigDecimal initNetAsset) {
        ImportRow(int rowNo, Map<String, String> values, LocalDate excelDate) {
            this(rowNo, values, excelDate, null, null, null);
        }

        String value(String field) {
            return values.get(field);
        }
    }

    private record RowValidation(List<ImportError> errors, ImportRow normalizedRow) {
    }

    private record ParsedSheet(List<ImportRow> rows, List<ImportError> headerErrors) {
    }
}
