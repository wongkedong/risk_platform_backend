package com.jxrisk.app.features.performance.report;

import com.jxdatamid.spi.model.AsyncReceipt;
import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.app.platform.config.PlatformDataSource;
import com.jxrisk.app.platform.event.DomainEventPublisher;
import com.jxrisk.app.platform.export.StreamExportWriter;
import com.jxrisk.ext.api.DomainEvent;
import com.jxrisk.ext.api.ErrorCode;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Portfolio report engine service for {@code ptlreport}: panels, historical report
 * snapshots, cards, comments, form-column layouts, custom templates, panel collections
 * and product-kind index configuration (MySQL), plus read-only compliance lookup
 * (ClickHouse) and asynchronous export through {@link StreamExportWriter} and
 * {@code export_task}.
 *
 * <p>All report HTML ({@code ptl_panel_info.CONTENT} and
 * {@code ptl_report_his_info.CONTENT}) is whitelist-sanitized by {@link HtmlSanitizer}
 * before persistence and again on output. The operator identity is always supplied by the
 * controller from {@code CurrentUserContext}; user-supplied operator fields are ignored.
 * Mutations publish {@code EVENT_REPORT_CHANGED} after transaction commit so L1 caches
 * are invalidated.</p>
 */
@Service
@ConditionalOnProperty(name = "features.performance.enabled", havingValue = "true", matchIfMissing = true)
public class ReportService {

    private static final String TENANT_ID = "default";
    private static final String SOURCE = "PERFORMANCE";
    private static final String DEFAULT_OPERATOR = "system";
    private static final String DEFAULT_PANEL_TYPE = "01";
    private static final String DEFAULT_PORT_TYPE = "2";
    private static final String DEFAULT_CONTENT_TYPE = "02";
    private static final String DEFAULT_CAN_SET_DISPLAY_FIELD = "N";
    private static final String DEFAULT_ORG_ID = "AUTO";
    private static final String DEFAULT_EFFECT_FLAG = "1";

    private final ReportPanelRepository panelRepository;
    private final ReportHistoryRepository historyRepository;
    private final ReportCardRepository cardRepository;
    private final ReportTemplateRepository templateRepository;
    private final DomainEventPublisher domainEventPublisher;
    private final JdbcTemplate jdbc;

    public ReportService(ReportPanelRepository panelRepository,
                         ReportHistoryRepository historyRepository,
                         ReportCardRepository cardRepository,
                         ReportTemplateRepository templateRepository,
                         DomainEventPublisher domainEventPublisher,
                         PlatformDataSource platformDataSource) {
        this.panelRepository = panelRepository;
        this.historyRepository = historyRepository;
        this.cardRepository = cardRepository;
        this.templateRepository = templateRepository;
        this.domainEventPublisher = domainEventPublisher;
        this.jdbc = platformDataSource.jdbcTemplate();
    }

    // ------------------------------------------------------------------ panels

    public List<Map<String, Object>> listPanels(String panelType, String classify, String relateId, String keyword) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (ReportPanelRepository.PanelRow row : panelRepository.findAll(panelType, classify, relateId, keyword)) {
            result.add(panelView(row));
        }
        return List.copyOf(result);
    }

    public Map<String, Object> getPanel(String panelId) {
        ReportPanelRepository.PanelRow row = panelRepository.findById(requireText(panelId, "panelId 不能为空"));
        if (row == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "报告面板不存在: " + panelId);
        }
        return panelView(row);
    }

    @Transactional
    public Map<String, Object> createPanel(Map<String, Object> body, String operator) {
        Map<String, Object> input = body == null ? Map.of() : body;
        String panelName = requireText(firstText(input, "panelName", "PANEL_NAME"), "面板名称不能为空");
        String panelId = firstNonBlank(firstText(input, "panelId", "PANEL_ID"),
                UUID.randomUUID().toString().replace("-", ""));
        LocalDateTime now = LocalDateTime.now();
        String user = normalizedOperator(operator);
        ReportPanelRepository.PanelRow row = new ReportPanelRepository.PanelRow(
                panelId,
                panelName,
                firstText(input, "parentPanelId", "PARENT_PANEL_ID"),
                longValue(input, "disOrder", "DIS_ORDER"),
                HtmlSanitizer.sanitize(firstText(input, "content", "CONTENT")),
                firstNonBlank(firstText(input, "panelType", "PANEL_TYPE"), DEFAULT_PANEL_TYPE),
                firstText(input, "panelClassify", "PANEL_CLASSIFY", "classify"),
                user,
                firstText(input, "createDept", "CREATE_DEPT"),
                now,
                user,
                now,
                firstNonBlank(firstText(input, "portType", "PORT_TYPE"), DEFAULT_PORT_TYPE),
                firstNonBlank(firstText(input, "contentType", "CONTENT_TYPE"), DEFAULT_CONTENT_TYPE),
                intValue(input, "isDefault", "IS_DEFAULT", 0),
                firstText(input, "relateId", "RELATE_ID"));
        panelRepository.insert(row);
        publishChanged("CREATE", ReportPanelRepository.TABLE, operator,
                Map.of("panelId", panelId));
        return panelView(row);
    }

    @Transactional
    public Map<String, Object> updatePanel(String panelId, Map<String, Object> body, String operator) {
        String key = requireText(panelId, "panelId 不能为空");
        ReportPanelRepository.PanelRow existing = panelRepository.findById(key);
        if (existing == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "报告面板不存在: " + key);
        }
        Map<String, Object> input = body == null ? Map.of() : body;
        String content = lookup(input, "content") != null || lookup(input, "CONTENT") != null
                ? HtmlSanitizer.sanitize(firstText(input, "content", "CONTENT"))
                : existing.content();
        LocalDateTime now = LocalDateTime.now();
        String user = normalizedOperator(operator);
        ReportPanelRepository.PanelRow row = new ReportPanelRepository.PanelRow(
                key,
                inputHint(input, "panelName", "PANEL_NAME", existing.panelName()),
                inputHint(input, "parentPanelId", "PARENT_PANEL_ID", existing.parentPanelId()),
                longValueOrFallback(input, "disOrder", "DIS_ORDER", existing.disOrder()),
                content,
                inputHint(input, "panelType", "PANEL_TYPE", existing.panelType()),
                inputHint(input, "panelClassify", "PANEL_CLASSIFY", "classify", existing.panelClassify()),
                existing.createUser(),
                inputHint(input, "createDept", "CREATE_DEPT", existing.createDept()),
                existing.createTime(),
                user,
                now,
                inputHint(input, "portType", "PORT_TYPE", existing.portType()),
                inputHint(input, "contentType", "CONTENT_TYPE", existing.contentType()),
                intValueOrFallback(input, "isDefault", "IS_DEFAULT", existing.isDefault()),
                inputHint(input, "relateId", "RELATE_ID", existing.relateId()));
        panelRepository.update(row);
        publishChanged("UPDATE", ReportPanelRepository.TABLE, operator, Map.of("panelId", key));
        return panelView(row);
    }

    @Transactional
    public Map<String, Object> deletePanel(String panelId, String operator) {
        String key = requireText(panelId, "panelId 不能为空");
        ReportPanelRepository.PanelRow existing = panelRepository.findById(key);
        if (existing == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "报告面板不存在: " + key);
        }
        panelRepository.delete(key);
        publishChanged("DELETE", ReportPanelRepository.TABLE, operator, Map.of("panelId", key));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("panelId", key);
        result.put("deleted", true);
        return result;
    }

    // ------------------------------------------------------------------ report histories

    public List<Map<String, Object>> listHistories(String panelId, String reportId) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (ReportHistoryRepository.HistoryRow row : historyRepository.findAll(panelId, reportId)) {
            result.add(historyView(row));
        }
        return List.copyOf(result);
    }

    @Transactional
    public Map<String, Object> createHistory(Map<String, Object> body, String operator) {
        Map<String, Object> input = body == null ? Map.of() : body;
        String panelId = requireText(firstText(input, "panelId", "PANEL_ID"), "panelId 不能为空");
        String reportId = firstNonBlank(firstText(input, "reportId", "REPORT_ID", "hisId"),
                UUID.randomUUID().toString().replace("-", ""));
        LocalDateTime now = LocalDateTime.now();
        String user = normalizedOperator(operator);
        String sanitizedContent = HtmlSanitizer.sanitize(firstText(input, "content", "CONTENT"));
        ReportHistoryRepository.HistoryRow existing = historyRepository.findByKey(reportId, panelId);
        ReportHistoryRepository.HistoryRow row;
        String operation;
        if (existing == null) {
            row = new ReportHistoryRepository.HistoryRow(
                    reportId,
                    panelId,
                    firstText(input, "reportName", "REPORT_NAME"),
                    sanitizedContent,
                    user,
                    now,
                    user,
                    now,
                    firstText(input, "createDept", "CREATE_DEPT"),
                    firstText(input, "remark", "REMARK"));
            historyRepository.insert(row);
            operation = "CREATE";
        } else {
            row = new ReportHistoryRepository.HistoryRow(
                    reportId,
                    panelId,
                    inputHint(input, "reportName", "REPORT_NAME", existing.reportName()),
                    lookup(input, "content") != null || lookup(input, "CONTENT") != null
                            ? sanitizedContent : existing.content(),
                    existing.createUser(),
                    existing.createTime(),
                    user,
                    now,
                    inputHint(input, "createDept", "CREATE_DEPT", existing.createDept()),
                    inputHint(input, "remark", "REMARK", existing.remark()));
            historyRepository.update(row);
            operation = "UPDATE";
        }
        publishChanged(operation, ReportHistoryRepository.TABLE, operator,
                Map.of("reportId", reportId, "panelId", panelId));
        return historyView(row);
    }

    @Transactional
    public Map<String, Object> deleteHistory(String reportId, String panelId, String operator) {
        String reportKey = requireText(reportId, "reportId 不能为空");
        String panelKey = requireText(panelId, "panelId 不能为空");
        ReportHistoryRepository.HistoryRow existing = historyRepository.findByKey(reportKey, panelKey);
        if (existing == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER,
                    "报告历史不存在: " + reportKey + "/" + panelKey);
        }
        historyRepository.delete(reportKey, panelKey);
        publishChanged("DELETE", ReportHistoryRepository.TABLE, operator,
                Map.of("reportId", reportKey, "panelId", panelKey));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("reportId", reportKey);
        result.put("panelId", panelKey);
        result.put("deleted", true);
        return result;
    }

    public List<Map<String, Object>> compliance(String hisId) {
        String id = requireText(hisId, "hisId 不能为空");
        return historyRepository.findCompliance(id);
    }

    // ------------------------------------------------------------------ cards

    public List<Map<String, Object>> listCards(String cardType1, String keyword) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (ReportCardRepository.CardRow row : cardRepository.findCards(cardType1, keyword)) {
            result.add(cardView(row));
        }
        return List.copyOf(result);
    }

    public Map<String, Object> getCard(String cardId) {
        ReportCardRepository.CardRow row = cardRepository.findCardById(requireText(cardId, "cardId 不能为空"));
        if (row == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "报告卡片不存在: " + cardId);
        }
        return cardView(row);
    }

    @Transactional
    public Map<String, Object> createCard(Map<String, Object> body, String operator) {
        Map<String, Object> input = body == null ? Map.of() : body;
        String cardName = requireText(firstText(input, "cardName", "CARD_NAME"), "卡片名称不能为空");
        String cardId = firstNonBlank(firstText(input, "cardId", "CARD_ID"),
                UUID.randomUUID().toString().replace("-", ""));
        LocalDateTime now = LocalDateTime.now();
        String user = normalizedOperator(operator);
        ReportCardRepository.CardRow row = new ReportCardRepository.CardRow(
                cardId,
                cardName,
                firstText(input, "cardType1", "CARD_TYPE_1"),
                firstText(input, "cardType2", "CARD_TYPE_2"),
                firstText(input, "url", "URL"),
                firstText(input, "thumbnailUrl", "THUMBNAIL_URL"),
                longValue(input, "width", "WIDTH"),
                longValue(input, "height", "HEIGHT"),
                user,
                now,
                user,
                now,
                longValueOrFallback(input, "filterDisplayField", "FILTER_DISPLAY_FIELD", 0L),
                firstText(input, "filterFieldType", "FILTER_FIELD_TYPE"),
                firstText(input, "cardTips", "CARD_TIPS"),
                firstText(input, "createDept", "CREATE_DEPT"),
                firstNonBlank(firstText(input, "canSetDisplayField", "CAN_SET_DISPLAY_FIELD"),
                        DEFAULT_CAN_SET_DISPLAY_FIELD),
                firstText(input, "cardDisplayType", "CARD_DISPLAY_TYPE"));
        cardRepository.insertCard(row);
        publishChanged("CREATE", ReportCardRepository.TABLE_CARD, operator, Map.of("cardId", cardId));
        return cardView(row);
    }

    @Transactional
    public Map<String, Object> updateCard(String cardId, Map<String, Object> body, String operator) {
        String key = requireText(cardId, "cardId 不能为空");
        ReportCardRepository.CardRow existing = cardRepository.findCardById(key);
        if (existing == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "报告卡片不存在: " + key);
        }
        Map<String, Object> input = body == null ? Map.of() : body;
        LocalDateTime now = LocalDateTime.now();
        String user = normalizedOperator(operator);
        ReportCardRepository.CardRow row = new ReportCardRepository.CardRow(
                key,
                inputHint(input, "cardName", "CARD_NAME", existing.cardName()),
                inputHint(input, "cardType1", "CARD_TYPE_1", existing.cardType1()),
                inputHint(input, "cardType2", "CARD_TYPE_2", existing.cardType2()),
                inputHint(input, "url", "URL", existing.url()),
                inputHint(input, "thumbnailUrl", "THUMBNAIL_URL", existing.thumbnailUrl()),
                longValueOrFallback(input, "width", "WIDTH", existing.width()),
                longValueOrFallback(input, "height", "HEIGHT", existing.height()),
                existing.createUser(),
                existing.createTime(),
                user,
                now,
                longValueOrFallback(input, "filterDisplayField", "FILTER_DISPLAY_FIELD",
                        existing.filterDisplayField()),
                inputHint(input, "filterFieldType", "FILTER_FIELD_TYPE", existing.filterFieldType()),
                inputHint(input, "cardTips", "CARD_TIPS", existing.cardTips()),
                inputHint(input, "createDept", "CREATE_DEPT", existing.createDept()),
                inputHint(input, "canSetDisplayField", "CAN_SET_DISPLAY_FIELD", existing.canSetDisplayField()),
                inputHint(input, "cardDisplayType", "CARD_DISPLAY_TYPE", existing.cardDisplayType()));
        cardRepository.updateCard(row);
        publishChanged("UPDATE", ReportCardRepository.TABLE_CARD, operator, Map.of("cardId", key));
        return cardView(row);
    }

    @Transactional
    public Map<String, Object> deleteCard(String cardId, String operator) {
        String key = requireText(cardId, "cardId 不能为空");
        ReportCardRepository.CardRow existing = cardRepository.findCardById(key);
        if (existing == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "报告卡片不存在: " + key);
        }
        cardRepository.deleteCard(key);
        publishChanged("DELETE", ReportCardRepository.TABLE_CARD, operator, Map.of("cardId", key));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("cardId", key);
        result.put("deleted", true);
        return result;
    }

    // ------------------------------------------------------------------ comments

    public List<Map<String, Object>> listComments(String cardId, String reportId) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (ReportCardRepository.CommentRow row : cardRepository.findComments(cardId, reportId)) {
            result.add(commentView(row));
        }
        return List.copyOf(result);
    }

    @Transactional
    public Map<String, Object> createComment(String cardId, Map<String, Object> body, String operator) {
        String pathCardId = requireText(cardId, "cardId 不能为空");
        Map<String, Object> input = body == null ? Map.of() : body;
        String seqNo = firstNonBlank(firstText(input, "seqNo", "SEQ_NO"),
                UUID.randomUUID().toString().replace("-", ""));
        String reportId = firstNonBlank(firstText(input, "reportId", "REPORT_ID", "hisId"), pathCardId);
        String cardProp = firstNonBlank(firstText(input, "cardProp", "CARD_PROP"), pathCardId);
        LocalDateTime now = LocalDateTime.now();
        String user = normalizedOperator(operator);
        ReportCardRepository.CommentRow row = new ReportCardRepository.CommentRow(
                seqNo,
                reportId,
                pathCardId,
                cardProp,
                firstText(input, "comment", "COMMENT"),
                user,
                now,
                user,
                now,
                firstText(input, "createDept", "CREATE_DEPT"),
                firstText(input, "remark", "REMARK"));
        cardRepository.insertComment(row);
        publishChanged("CREATE", ReportCardRepository.TABLE_COMMENT, operator,
                Map.of("seqNo", seqNo, "cardId", pathCardId, "reportId", reportId));
        return commentView(row);
    }

    @Transactional
    public Map<String, Object> deleteComment(String seqNo, String operator) {
        String key = requireText(seqNo, "seqNo 不能为空");
        ReportCardRepository.CommentRow existing = cardRepository.findCommentById(key);
        if (existing == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "卡片评论不存在: " + key);
        }
        cardRepository.deleteComment(key);
        publishChanged("DELETE", ReportCardRepository.TABLE_COMMENT, operator, Map.of("seqNo", key));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("seqNo", key);
        result.put("deleted", true);
        return result;
    }

    // ------------------------------------------------------------------ form cols

    public List<Map<String, Object>> listFormCols() {
        List<Map<String, Object>> result = new ArrayList<>();
        for (ReportCardRepository.FormColsRow row : cardRepository.findAllFormCols()) {
            result.add(formColsView(row));
        }
        return List.copyOf(result);
    }

    public Map<String, Object> getFormCols(String currentCardId) {
        ReportCardRepository.FormColsRow row = cardRepository.findFormColsById(
                requireText(currentCardId, "currentCardId 不能为空"));
        if (row == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "卡片表单列配置不存在: " + currentCardId);
        }
        return formColsView(row);
    }

    @Transactional
    public Map<String, Object> createFormCols(Map<String, Object> body, String operator) {
        Map<String, Object> input = body == null ? Map.of() : body;
        String currentCardId = requireText(
                firstText(input, "currentCardId", "CURRENT_CARD_ID", "cardId"), "currentCardId 不能为空");
        LocalDateTime now = LocalDateTime.now();
        String user = normalizedOperator(operator);
        ReportCardRepository.FormColsRow row = new ReportCardRepository.FormColsRow(
                currentCardId,
                firstText(input, "formCols", "FORM_COLS"),
                firstText(input, "formColsName", "FORM_COLS_NAME"),
                user,
                firstText(input, "createDept", "CREATE_DEPT"),
                now,
                user,
                now,
                firstText(input, "type", "TYPE"));
        cardRepository.insertFormCols(row);
        publishChanged("CREATE", ReportCardRepository.TABLE_FORM_COLS, operator,
                Map.of("currentCardId", currentCardId));
        return formColsView(row);
    }

    @Transactional
    public Map<String, Object> updateFormCols(String currentCardId, Map<String, Object> body, String operator) {
        String key = requireText(currentCardId, "currentCardId 不能为空");
        ReportCardRepository.FormColsRow existing = cardRepository.findFormColsById(key);
        if (existing == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "卡片表单列配置不存在: " + key);
        }
        Map<String, Object> input = body == null ? Map.of() : body;
        LocalDateTime now = LocalDateTime.now();
        String user = normalizedOperator(operator);
        ReportCardRepository.FormColsRow row = new ReportCardRepository.FormColsRow(
                key,
                inputHint(input, "formCols", "FORM_COLS", existing.formCols()),
                inputHint(input, "formColsName", "FORM_COLS_NAME", existing.formColsName()),
                existing.createUser(),
                inputHint(input, "createDept", "CREATE_DEPT", existing.createDept()),
                existing.createTime(),
                user,
                now,
                inputHint(input, "type", "TYPE", existing.type()));
        cardRepository.updateFormCols(row);
        publishChanged("UPDATE", ReportCardRepository.TABLE_FORM_COLS, operator,
                Map.of("currentCardId", key));
        return formColsView(row);
    }

    @Transactional
    public Map<String, Object> deleteFormCols(String currentCardId, String operator) {
        String key = requireText(currentCardId, "currentCardId 不能为空");
        ReportCardRepository.FormColsRow existing = cardRepository.findFormColsById(key);
        if (existing == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "卡片表单列配置不存在: " + key);
        }
        cardRepository.deleteFormCols(key);
        publishChanged("DELETE", ReportCardRepository.TABLE_FORM_COLS, operator,
                Map.of("currentCardId", key));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("currentCardId", key);
        result.put("deleted", true);
        return result;
    }

    // ------------------------------------------------------------------ templates

    public List<Map<String, Object>> listTemplates(String templateType) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (ReportTemplateRepository.TemplateRow row : templateRepository.findAllTemplates(templateType)) {
            result.add(templateView(row));
        }
        return List.copyOf(result);
    }

    @Transactional
    public Map<String, Object> createTemplate(Map<String, Object> body, String operator) {
        Map<String, Object> input = body == null ? Map.of() : body;
        String templateType = requireText(firstText(input, "templateType", "TEMPLATE_TYPE"), "模板类型不能为空");
        String templatePurpose = requireText(
                firstText(input, "templatePurpose", "TEMPLATE_PURPOSE"), "模板用途不能为空");
        String id = firstNonBlank(firstText(input, "id", "ID", "templateId"),
                UUID.randomUUID().toString().replace("-", ""));
        String now = templateTimestamp();
        String user = normalizedOperator(operator);
        Long version = longValueOrFallback(input, "version", "VERSION", 1L);
        ReportTemplateRepository.TemplateRow row = new ReportTemplateRepository.TemplateRow(
                id,
                firstText(input, "templateName", "TEMPLATE_NAME"),
                templateType,
                templatePurpose,
                firstText(input, "templateStr", "TEMPLATE_STR"),
                version,
                user,
                now,
                user,
                now);
        templateRepository.insertTemplate(row);
        publishChanged("CREATE", ReportTemplateRepository.TABLE_TEMPLATE, operator, Map.of("id", id));
        return templateView(row);
    }

    @Transactional
    public Map<String, Object> updateTemplate(String id, Map<String, Object> body, String operator) {
        String key = requireText(id, "id 不能为空");
        ReportTemplateRepository.TemplateRow existing = templateRepository.findTemplateById(key);
        if (existing == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "自定义模板不存在: " + key);
        }
        Map<String, Object> input = body == null ? Map.of() : body;
        String now = templateTimestamp();
        String user = normalizedOperator(operator);
        ReportTemplateRepository.TemplateRow row = new ReportTemplateRepository.TemplateRow(
                key,
                inputHint(input, "templateName", "TEMPLATE_NAME", existing.templateName()),
                inputHint(input, "templateType", "TEMPLATE_TYPE", existing.templateType()),
                inputHint(input, "templatePurpose", "TEMPLATE_PURPOSE", existing.templatePurpose()),
                inputHint(input, "templateStr", "TEMPLATE_STR", existing.templateStr()),
                longValueOrFallback(input, "version", "VERSION", existing.version()),
                existing.tmCreater(),
                existing.tmCreateTime(),
                user,
                now);
        templateRepository.updateTemplate(row);
        publishChanged("UPDATE", ReportTemplateRepository.TABLE_TEMPLATE, operator, Map.of("id", key));
        return templateView(row);
    }

    @Transactional
    public Map<String, Object> deleteTemplate(String id, String operator) {
        String key = requireText(id, "id 不能为空");
        ReportTemplateRepository.TemplateRow existing = templateRepository.findTemplateById(key);
        if (existing == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "自定义模板不存在: " + key);
        }
        templateRepository.deleteTemplate(key);
        publishChanged("DELETE", ReportTemplateRepository.TABLE_TEMPLATE, operator, Map.of("id", key));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", key);
        result.put("deleted", true);
        return result;
    }

    // ------------------------------------------------------------------ collections

    public List<Map<String, Object>> listCollections(String panelId, String creater) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (ReportTemplateRepository.CollectRow row : templateRepository.findAllCollections(panelId, creater)) {
            result.add(collectView(row));
        }
        return List.copyOf(result);
    }

    @Transactional
    public Map<String, Object> createCollection(Map<String, Object> body, String operator) {
        Map<String, Object> input = body == null ? Map.of() : body;
        String panelId = requireText(firstText(input, "panelId", "PANEL_ID"), "panelId 不能为空");
        String id = firstNonBlank(firstText(input, "id", "ID", "collectId"),
                UUID.randomUUID().toString().replace("-", ""));
        LocalDateTime now = LocalDateTime.now();
        String user = normalizedOperator(operator);
        ReportTemplateRepository.CollectRow row = new ReportTemplateRepository.CollectRow(
                id,
                panelId,
                intValueOrFallback(input, "collectOrder", "COLLECT_ORDER", 0),
                firstText(input, "isDefault", "IS_DEFAULT"),
                now,
                user,
                firstNonBlank(firstText(input, "tmOrgId", "TM_ORGID", "orgId"), DEFAULT_ORG_ID),
                now,
                user,
                DEFAULT_EFFECT_FLAG,
                firstText(input, "tmField1", "TM_FIELD1"),
                firstText(input, "tmField2", "TM_FIELD2"),
                firstText(input, "tmField3", "TM_FIELD3"));
        templateRepository.insertCollection(row);
        publishChanged("CREATE", ReportTemplateRepository.TABLE_COLLECT, operator,
                Map.of("id", id, "panelId", panelId));
        return collectView(row);
    }

    @Transactional
    public Map<String, Object> deleteCollection(String id, String panelId, String operator) {
        String collectionId = firstText(Map.of("id", id == null ? "" : id), "id");
        if (collectionId != null) {
            ReportTemplateRepository.CollectRow existing = templateRepository.findCollectionById(collectionId);
            if (existing == null) {
                throw new PlatformException(ErrorCode.INVALID_PARAMETER, "面板收藏不存在: " + collectionId);
            }
            templateRepository.deleteCollection(collectionId);
            publishChanged("DELETE", ReportTemplateRepository.TABLE_COLLECT, operator,
                    Map.of("id", collectionId, "panelId", existing.panelId()));
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("id", collectionId);
            result.put("deleted", true);
            return result;
        }
        String panelKey = requireText(panelId, "id 或 panelId 不能为空");
        List<ReportTemplateRepository.CollectRow> rows = templateRepository.findAllCollections(panelKey, null);
        int deletedCount = 0;
        for (ReportTemplateRepository.CollectRow row : rows) {
            deletedCount += templateRepository.deleteCollection(row.id());
        }
        publishChanged("DELETE", ReportTemplateRepository.TABLE_COLLECT, operator,
                Map.of("panelId", panelKey, "deletedCount", deletedCount));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("panelId", panelKey);
        result.put("deleted", deletedCount > 0);
        result.put("deletedCount", deletedCount);
        return result;
    }

    // ------------------------------------------------------------------ kind config

    public List<Map<String, Object>> listKindConfigs() {
        List<Map<String, Object>> result = new ArrayList<>();
        for (ReportTemplateRepository.KindConfRow row : templateRepository.findAllKindConfigs()) {
            result.add(kindConfView(row));
        }
        return List.copyOf(result);
    }

    public Map<String, Object> getKindConfig(String prodKindId) {
        ReportTemplateRepository.KindConfRow row = templateRepository.findKindConfById(
                requireText(prodKindId, "prodKindId 不能为空"));
        if (row == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "产品分类配置不存在: " + prodKindId);
        }
        return kindConfView(row);
    }

    @Transactional
    public Map<String, Object> createKindConfig(Map<String, Object> body, String operator) {
        Map<String, Object> input = body == null ? Map.of() : body;
        String prodKindName = requireText(
                firstText(input, "prodKindName", "PROD_KIND_NAME"), "产品分类名称不能为空");
        String prodKindId = firstNonBlank(firstText(input, "prodKindId", "PROD_KIND_ID"),
                UUID.randomUUID().toString().replace("-", ""));
        LocalDateTime now = LocalDateTime.now();
        String user = normalizedOperator(operator);
        ReportTemplateRepository.KindConfRow row = new ReportTemplateRepository.KindConfRow(
                prodKindId,
                prodKindName,
                firstText(input, "indexCode", "INDEX_CODE"),
                firstText(input, "confParams", "CONF_PARAMS"),
                user,
                firstText(input, "createDept", "CREATE_DEPT"),
                now,
                user,
                now);
        templateRepository.insertKindConf(row);
        publishChanged("CREATE", ReportTemplateRepository.TABLE_KIND_CONF, operator,
                Map.of("prodKindId", prodKindId));
        return kindConfView(row);
    }

    @Transactional
    public Map<String, Object> updateKindConfig(String prodKindId, Map<String, Object> body, String operator) {
        String key = requireText(prodKindId, "prodKindId 不能为空");
        ReportTemplateRepository.KindConfRow existing = templateRepository.findKindConfById(key);
        if (existing == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "产品分类配置不存在: " + key);
        }
        Map<String, Object> input = body == null ? Map.of() : body;
        LocalDateTime now = LocalDateTime.now();
        String user = normalizedOperator(operator);
        ReportTemplateRepository.KindConfRow row = new ReportTemplateRepository.KindConfRow(
                key,
                inputHint(input, "prodKindName", "PROD_KIND_NAME", existing.prodKindName()),
                inputHint(input, "indexCode", "INDEX_CODE", existing.indexCode()),
                inputHint(input, "confParams", "CONF_PARAMS", existing.confParams()),
                existing.createUser(),
                inputHint(input, "createDept", "CREATE_DEPT", existing.createDept()),
                existing.createTime(),
                user,
                now);
        templateRepository.updateKindConf(row);
        publishChanged("UPDATE", ReportTemplateRepository.TABLE_KIND_CONF, operator,
                Map.of("prodKindId", key));
        return kindConfView(row);
    }

    @Transactional
    public Map<String, Object> deleteKindConfig(String prodKindId, String operator) {
        String key = requireText(prodKindId, "prodKindId 不能为空");
        ReportTemplateRepository.KindConfRow existing = templateRepository.findKindConfById(key);
        if (existing == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "产品分类配置不存在: " + key);
        }
        templateRepository.deleteKindConf(key);
        publishChanged("DELETE", ReportTemplateRepository.TABLE_KIND_CONF, operator,
                Map.of("prodKindId", key));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("prodKindId", key);
        result.put("deleted", true);
        return result;
    }

    // ------------------------------------------------------------------ async export

    public AsyncReceipt export(Map<String, Object> body, String operator) {
        Map<String, Object> input = body == null ? Map.of() : body;
        String effectiveOperator = normalizedOperator(operator);
        String kind = firstNonBlank(firstText(input, "exportType", "type", "kind", "dataset"), "REPORT")
                .toUpperCase(Locale.ROOT);
        String fileType = normalizeFileType(firstText(input, "fileType", "file_type"));
        String extension = "CSV".equals(fileType) ? "csv" : "xlsx";
        String exportName = firstNonBlank(firstText(input, "exportName", "export_name", "fileName"),
                "绩效报告导出");
        String storedFileName = exportName + "." + extension;

        List<String> headers = new ArrayList<>();
        List<List<?>> rows = new ArrayList<>();
        collectExportData(kind, input, headers, rows);

        String taskId = "rpt-" + UUID.randomUUID().toString().replace("-", "");
        String instanceId = "inst-" + UUID.randomUUID().toString().replace("-", "");
        Path file;
        try {
            Path dir = Path.of("target", "performance-exports");
            Files.createDirectories(dir);
            file = dir.resolve(taskId + "." + extension);
            try (OutputStream out = Files.newOutputStream(file)) {
                if ("CSV".equals(fileType)) {
                    StreamExportWriter.writeCsv(out, headers, rows, true);
                } else {
                    StreamExportWriter.writeXlsx(out, "绩效报告", headers, rows);
                }
            }
        } catch (IOException ex) {
            throw new PlatformException(ErrorCode.SYSTEM_ERROR, "绩效报告导出失败: " + ex.getMessage(), ex);
        }
        String resultFile = file.toAbsolutePath().toString();
        registerExportTask(taskId, effectiveOperator, exportName, kind, fileType,
                storedFileName, resultFile, rows.size(), input);
        return AsyncReceipt.queued(taskId, instanceId, "REPORT_EXPORT", Instant.now());
    }

    private void collectExportData(String kind, Map<String, Object> input,
                                   List<String> headers, List<List<?>> rows) {
        switch (kind) {
            case "PANEL", "PANELS" -> {
                headers.addAll(List.of("panelId", "panelName", "panelType", "panelClassify",
                        "relateId", "createUser", "createTime"));
                for (ReportPanelRepository.PanelRow row : panelRepository.findAll(
                        firstText(input, "panelType"), firstText(input, "panelClassify", "classify"),
                        firstText(input, "relateId"), firstText(input, "keyword"))) {
                    rows.add(List.of(nullToEmpty(row.panelId()), nullToEmpty(row.panelName()),
                            nullToEmpty(row.panelType()), nullToEmpty(row.panelClassify()),
                            nullToEmpty(row.relateId()), nullToEmpty(row.createUser()),
                            row.createTime() == null ? "" : row.createTime().toString()));
                }
            }
            case "CARD", "CARDS" -> {
                headers.addAll(List.of("cardId", "cardName", "cardType1", "cardType2", "url",
                        "createUser", "createTime"));
                for (ReportCardRepository.CardRow row : cardRepository.findCards(
                        firstText(input, "cardType1"), firstText(input, "keyword"))) {
                    rows.add(List.of(nullToEmpty(row.cardId()), nullToEmpty(row.cardName()),
                            nullToEmpty(row.cardType1()), nullToEmpty(row.cardType2()),
                            nullToEmpty(row.url()), nullToEmpty(row.createUser()),
                            row.createTime() == null ? "" : row.createTime().toString()));
                }
            }
            case "TEMPLATE", "TEMPLATES" -> {
                headers.addAll(List.of("id", "templateName", "templateType", "templatePurpose",
                        "version", "tmCreater", "tmCreateTime"));
                for (ReportTemplateRepository.TemplateRow row
                        : templateRepository.findAllTemplates(firstText(input, "templateType"))) {
                    rows.add(List.of(nullToEmpty(row.id()), nullToEmpty(row.templateName()),
                            nullToEmpty(row.templateType()), nullToEmpty(row.templatePurpose()),
                            row.version() == null ? "" : row.version(),
                            nullToEmpty(row.tmCreater()), nullToEmpty(row.tmCreateTime())));
                }
            }
            case "COLLECTION", "COLLECTIONS" -> {
                headers.addAll(List.of("id", "panelId", "collectOrder", "isDefault",
                        "tmCreater", "tmCreateTime"));
                for (ReportTemplateRepository.CollectRow row : templateRepository.findAllCollections(
                        firstText(input, "panelId"), firstText(input, "tmCreater"))) {
                    rows.add(List.of(nullToEmpty(row.id()), nullToEmpty(row.panelId()),
                            row.collectOrder() == null ? 0 : row.collectOrder(),
                            nullToEmpty(row.isDefault()), nullToEmpty(row.tmCreater()),
                            row.tmCreateTime() == null ? "" : row.tmCreateTime().toString()));
                }
            }
            case "KIND", "KIND_CONFIG", "KIND_CONFIGS" -> {
                headers.addAll(List.of("prodKindId", "prodKindName", "indexCode", "confParams",
                        "createUser", "createTime"));
                for (ReportTemplateRepository.KindConfRow row : templateRepository.findAllKindConfigs()) {
                    rows.add(List.of(nullToEmpty(row.prodKindId()), nullToEmpty(row.prodKindName()),
                            nullToEmpty(row.indexCode()), nullToEmpty(row.confParams()),
                            nullToEmpty(row.createUser()),
                            row.createTime() == null ? "" : row.createTime().toString()));
                }
            }
            case "PERFORMANCE", "ATTRIBUTION", "DETAIL", "ROWS" -> {
                if (!collectProvidedRows(input, headers, rows)) {
                    collectHistoryRows(input, headers, rows);
                }
            }
            default -> collectHistoryRows(input, headers, rows);
        }
    }

    private void collectHistoryRows(Map<String, Object> input,
                                    List<String> headers, List<List<?>> rows) {
        headers.addAll(List.of("reportId", "panelId", "reportName", "content",
                "createUser", "createTime", "remark"));
        for (ReportHistoryRepository.HistoryRow row : historyRepository.findAll(
                firstText(input, "panelId"), firstText(input, "reportId", "hisId"))) {
            rows.add(List.of(nullToEmpty(row.reportId()), nullToEmpty(row.panelId()),
                    nullToEmpty(row.reportName()),
                    nullToEmpty(row.content() == null ? null : HtmlSanitizer.sanitize(row.content())),
                    nullToEmpty(row.createUser()),
                    row.createTime() == null ? "" : row.createTime().toString(),
                    nullToEmpty(row.remark())));
        }
    }

    private boolean collectProvidedRows(Map<String, Object> input,
                                        List<String> headers, List<List<?>> rows) {
        Object raw = firstPresent(input, "rows", "items", "data", "records");
        if (!(raw instanceof Collection<?> collection) || collection.isEmpty()) {
            return false;
        }
        List<Map<String, Object>> maps = new ArrayList<>();
        for (Object item : collection) {
            if (item instanceof Map<?, ?> map) {
                Map<String, Object> converted = new LinkedHashMap<>();
                map.forEach((k, v) -> {
                    if (k != null) {
                        converted.put(String.valueOf(k), v);
                    }
                });
                maps.add(converted);
            }
        }
        if (maps.isEmpty()) {
            return false;
        }
        for (String key : maps.get(0).keySet()) {
            headers.add(key);
        }
        for (Map<String, Object> map : maps) {
            List<Object> row = new ArrayList<>(headers.size());
            for (String header : headers) {
                Object value = map.get(header);
                row.add(value == null ? "" : value);
            }
            rows.add(row);
        }
        return true;
    }

    private void registerExportTask(String taskId, String operator, String exportName,
                                    String functionCode, String fileType, String fileName,
                                    String resultFile, long totalRows, Map<String, Object> params) {
        Timestamp now = Timestamp.valueOf(LocalDateTime.now());
        String user = normalizedOperator(operator);
        try {
            jdbc.update("INSERT INTO export_task "
                            + "(TASK_ID, FUNCTION_NAME, FUNCTION_CODE, USER_ID, USER_NAME, FILE_TYPE, "
                            + "BUSINESS_PARAMS, VIEW_PARAMS, PARAM_MD5, STATUS, RETRY_COUNT, "
                            + "REUSLT_FILE, FILE_NAME, TOTAL_ROWS, CREATED_TIME, UPDATE_TIME, "
                            + "LOCK_VERSION, DEL_FLAG) "
                            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    taskId, exportName, "REPORT_EXPORT", user, user, fileType,
                    safeParams(params), safeParams(params), "0", "QUEUED", 0,
                    resultFile, fileName, totalRows, now, now, 0, 0);
        } catch (RuntimeException ignored) {
            // export_task is optional outside the full download-center schema.
        }
        try {
            jdbc.update("INSERT INTO user_download_task "
                            + "(REQUEST_ID, USER_ID, FILE_NAME, FILE_DATA_SIZE, TOTAL_DATA_SIZE, "
                            + "CURRENT_PROGRESS, STATUS, CREATE_USER, CREATE_TIME, UPDATE_USER, UPDATE_TIME) "
                            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    taskId, user, fileName, 0, totalRows, BigDecimal.ZERO, "queued",
                    user, now, user, now);
        } catch (RuntimeException ignored) {
            // user_download_task is optional outside the full download-center schema.
        }
    }

    // ------------------------------------------------------------------ views

    private Map<String, Object> panelView(ReportPanelRepository.PanelRow row) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("panelId", row.panelId());
        view.put("panelName", row.panelName());
        view.put("parentPanelId", row.parentPanelId());
        view.put("disOrder", row.disOrder());
        view.put("content", HtmlSanitizer.sanitize(row.content()));
        view.put("panelType", row.panelType());
        view.put("panelClassify", row.panelClassify());
        view.put("createUser", row.createUser());
        view.put("createDept", row.createDept());
        view.put("createTime", row.createTime() == null ? null : row.createTime().toString());
        view.put("updateUser", row.updateUser());
        view.put("updateTime", row.updateTime() == null ? null : row.updateTime().toString());
        view.put("portType", row.portType());
        view.put("contentType", row.contentType());
        view.put("isDefault", row.isDefault());
        view.put("relateId", row.relateId());
        return view;
    }

    private Map<String, Object> historyView(ReportHistoryRepository.HistoryRow row) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("reportId", row.reportId());
        view.put("panelId", row.panelId());
        view.put("reportName", row.reportName());
        view.put("content", HtmlSanitizer.sanitize(row.content()));
        view.put("createUser", row.createUser());
        view.put("createTime", row.createTime() == null ? null : row.createTime().toString());
        view.put("updateUser", row.updateUser());
        view.put("updateTime", row.updateTime() == null ? null : row.updateTime().toString());
        view.put("createDept", row.createDept());
        view.put("remark", row.remark());
        return view;
    }

    private Map<String, Object> cardView(ReportCardRepository.CardRow row) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("cardId", row.cardId());
        view.put("cardName", row.cardName());
        view.put("cardType1", row.cardType1());
        view.put("cardType2", row.cardType2());
        view.put("url", row.url());
        view.put("thumbnailUrl", row.thumbnailUrl());
        view.put("width", row.width());
        view.put("height", row.height());
        view.put("createUser", row.createUser());
        view.put("createTime", row.createTime() == null ? null : row.createTime().toString());
        view.put("updateUser", row.updateUser());
        view.put("updateTime", row.updateTime() == null ? null : row.updateTime().toString());
        view.put("filterDisplayField", row.filterDisplayField());
        view.put("filterFieldType", row.filterFieldType());
        view.put("cardTips", row.cardTips());
        view.put("createDept", row.createDept());
        view.put("canSetDisplayField", row.canSetDisplayField());
        view.put("cardDisplayType", row.cardDisplayType());
        return view;
    }

    private Map<String, Object> commentView(ReportCardRepository.CommentRow row) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("seqNo", row.seqNo());
        view.put("reportId", row.reportId());
        view.put("cardId", row.cardId());
        view.put("cardProp", row.cardProp());
        view.put("comment", row.comment());
        view.put("createUser", row.createUser());
        view.put("createTime", row.createTime() == null ? null : row.createTime().toString());
        view.put("updateUser", row.updateUser());
        view.put("updateTime", row.updateTime() == null ? null : row.updateTime().toString());
        view.put("createDept", row.createDept());
        view.put("remark", row.remark());
        return view;
    }

    private Map<String, Object> formColsView(ReportCardRepository.FormColsRow row) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("currentCardId", row.currentCardId());
        view.put("formCols", row.formCols());
        view.put("formColsName", row.formColsName());
        view.put("createUser", row.createUser());
        view.put("createDept", row.createDept());
        view.put("createTime", row.createTime() == null ? null : row.createTime().toString());
        view.put("updateUser", row.updateUser());
        view.put("updateTime", row.updateTime() == null ? null : row.updateTime().toString());
        view.put("type", row.type());
        return view;
    }

    private Map<String, Object> templateView(ReportTemplateRepository.TemplateRow row) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", row.id());
        view.put("templateName", row.templateName());
        view.put("templateType", row.templateType());
        view.put("templatePurpose", row.templatePurpose());
        view.put("templateStr", row.templateStr());
        view.put("version", row.version());
        view.put("tmCreater", row.tmCreater());
        view.put("tmCreateTime", row.tmCreateTime());
        view.put("tmUpdater", row.tmUpdater());
        view.put("tmUpdateTime", row.tmUpdateTime());
        return view;
    }

    private Map<String, Object> collectView(ReportTemplateRepository.CollectRow row) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", row.id());
        view.put("panelId", row.panelId());
        view.put("collectOrder", row.collectOrder());
        view.put("isDefault", row.isDefault());
        view.put("tmCreateTime", row.tmCreateTime() == null ? null : row.tmCreateTime().toString());
        view.put("tmCreater", row.tmCreater());
        view.put("tmOrgId", row.tmOrgId());
        view.put("tmUpdateTime", row.tmUpdateTime() == null ? null : row.tmUpdateTime().toString());
        view.put("tmUpdater", row.tmUpdater());
        view.put("tmEffectFlag", row.tmEffectFlag());
        view.put("tmField1", row.tmField1());
        view.put("tmField2", row.tmField2());
        view.put("tmField3", row.tmField3());
        return view;
    }

    private Map<String, Object> kindConfView(ReportTemplateRepository.KindConfRow row) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("prodKindId", row.prodKindId());
        view.put("prodKindName", row.prodKindName());
        view.put("indexCode", row.indexCode());
        view.put("confParams", row.confParams());
        view.put("createUser", row.createUser());
        view.put("createDept", row.createDept());
        view.put("createTime", row.createTime() == null ? null : row.createTime().toString());
        view.put("updateUser", row.updateUser());
        view.put("updateTime", row.updateTime() == null ? null : row.updateTime().toString());
        return view;
    }

    // ------------------------------------------------------------------ events

    private void publishChanged(String operation, String table, String operator,
                                Map<String, Object> extra) {
        String bizDate = LocalDate.now().toString();
        List<String> tables = List.of(table);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("operation", operation);
        payload.put("operatorId", normalizedOperator(operator));
        payload.put("affectedResources", tables);
        payload.put("affectedBizDates", List.of(bizDate));
        payload.put("invalidateL1", true);
        if (extra != null) {
            payload.putAll(extra);
        }
        domainEventPublisher.publishAfterCommit(new DomainEvent(
                UUID.randomUUID().toString().replace("-", ""),
                DomainEvent.EVENT_REPORT_CHANGED,
                SOURCE,
                DomainEvent.STATE_SUCCEEDED,
                TENANT_ID,
                bizDate,
                tables,
                tables,
                tables,
                Instant.now(),
                payload));
    }

    // ------------------------------------------------------------------ helpers

    private static String templateTimestamp() {
        return LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
    }

    private static String normalizeFileType(String raw) {
        if (raw == null || raw.isBlank()) {
            return "XLSX";
        }
        String upper = raw.trim().toUpperCase(Locale.ROOT);
        return "CSV".equals(upper) ? "CSV" : "XLSX";
    }

    private static String safeParams(Map<String, Object> params) {
        if (params == null || params.isEmpty()) {
            return "{}";
        }
        String text = String.valueOf(params);
        return text.length() > 2000 ? text.substring(0, 2000) : text;
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private static String requireText(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, message);
        }
        return value.trim();
    }

    private static String normalizedOperator(String operator) {
        return operator == null || operator.isBlank() ? DEFAULT_OPERATOR : operator.trim();
    }

    private static String firstNonBlank(String first, String fallback) {
        if (first != null && !first.isBlank()) {
            return first.trim();
        }
        if (fallback != null && !fallback.isBlank()) {
            return fallback.trim();
        }
        return null;
    }

    private static String firstText(Map<String, Object> map, String... keys) {
        for (String key : keys) {
            String value = text(map, key);
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    private static String text(Map<String, Object> map, String key) {
        Object value = lookup(map, key);
        if (value == null) {
            return null;
        }
        String text = String.valueOf(value).trim();
        return text.isEmpty() || "null".equalsIgnoreCase(text) ? null : text;
    }

    private static String inputHint(Map<String, Object> map, String key1, String key2, String fallback) {
        String value = firstText(map, key1, key2);
        return value == null ? fallback : value;
    }

    private static String inputHint(Map<String, Object> map, String key1, String key2,
                                    String key3, String fallback) {
        String value = firstText(map, key1, key2, key3);
        return value == null ? fallback : value;
    }

    private static Long longValue(Map<String, Object> map, String... keys) {
        Object value = firstPresent(map, keys);
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        String text = String.valueOf(value).trim();
        if (text.isEmpty() || "null".equalsIgnoreCase(text)) {
            return null;
        }
        try {
            return Long.parseLong(text);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static Long longValueOrFallback(Map<String, Object> map, String key1, String key2, Long fallback) {
        Long value = longValue(map, key1, key2);
        return value == null ? fallback : value;
    }

    private static Integer intValue(Map<String, Object> map, String key1, String key2, Integer fallback) {
        Long value = longValue(map, key1, key2);
        return value == null ? fallback : value.intValue();
    }

    private static Integer intValueOrFallback(Map<String, Object> map, String key1, String key2, Integer fallback) {
        Long value = longValue(map, key1, key2);
        return value == null ? fallback : value.intValue();
    }

    private static Object firstPresent(Map<String, Object> map, String... keys) {
        for (String key : keys) {
            Object value = lookup(map, key);
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    private static Object lookup(Map<String, Object> map, String key) {
        if (map == null || map.isEmpty()) {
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
        return key.toLowerCase(Locale.ROOT).replace("_", "").replace("-", "");
    }
}
