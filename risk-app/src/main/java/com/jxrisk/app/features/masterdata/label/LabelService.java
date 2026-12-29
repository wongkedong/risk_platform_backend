package com.jxrisk.app.features.masterdata.label;

import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.app.platform.event.DomainEventPublisher;
import com.jxrisk.ext.api.DomainEvent;
import com.jxrisk.ext.api.EntityDeleteGuardExt;
import com.jxrisk.ext.api.ErrorCode;
import com.jxrisk.ext.api.PageResult;
import com.jxrisk.ext.api.masterdata.LabelView;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Label system ({@code labelsystem}) service. Publishes {@code MASTERDATA_LABEL_CHANGED}
 * after transaction commit and invokes all delete guards before removing a label.
 */
@Service
public class LabelService {

    public static final String EVENT_LABEL_CHANGED = "MASTERDATA_LABEL_CHANGED";
    public static final String ENTITY_TYPE_LABEL = "LABEL";

    private static final String TENANT_ID = "default";
    private static final List<String> LABEL_TABLES = List.of(
            "cjc_label_info", "cjc_label_attr_cfg", "cjc_label_params",
            "cjc_label_params_ctrl", "cjc_label_sat_field");

    private final LabelRepository labelRepository;
    private final List<EntityDeleteGuardExt> deleteGuards;
    private final DomainEventPublisher domainEventPublisher;

    public LabelService(LabelRepository labelRepository,
                        List<EntityDeleteGuardExt> deleteGuards,
                        DomainEventPublisher domainEventPublisher) {
        this.labelRepository = labelRepository;
        this.deleteGuards = deleteGuards == null ? List.of() : List.copyOf(deleteGuards);
        this.domainEventPublisher = domainEventPublisher;
    }

    public PageResult<LabelView> pageLabels(String keyword, int pageNo, int pageSize) {
        int safePageNo = Math.max(1, pageNo);
        int safePageSize = Math.max(1, Math.min(200, pageSize));
        long total = labelRepository.count(keyword);
        int offset = (safePageNo - 1) * safePageSize;
        List<LabelRepository.LabelRow> rows = labelRepository.findPage(keyword, offset, safePageSize);
        List<LabelView> items = new ArrayList<>(rows.size());
        for (LabelRepository.LabelRow row : rows) {
            items.add(toView(row));
        }
        return PageResult.of(items, total, safePageNo, safePageSize);
    }

    public LabelView getLabel(String labelId) {
        return toView(requireLabel(labelId));
    }

    @Transactional
    public LabelView createLabel(LabelRequest request, String operator) {
        if (request == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "标签不能为空");
        }
        String labelId = request.labelId() == null || request.labelId().isBlank()
                ? "LBL" + UUID.randomUUID().toString().replace("-", "").substring(0, 29)
                : request.labelId().trim();
        if (labelId.length() > 32) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "标签编号长度不能超过 32");
        }
        if (labelRepository.findById(labelId) != null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "标签编号已存在: " + labelId);
        }
        LabelRepository.LabelRow row = new LabelRepository.LabelRow(
                labelId,
                request.labelName(),
                request.labelDesc(),
                request.labelType(),
                request.labelSourceTable(),
                request.dynamic() != null && request.dynamic(),
                request.sortOrder() == null ? 0 : request.sortOrder(),
                request.dateDim(),
                request.labelGroupNo());
        labelRepository.insert(row);
        publishLabelChanged(operator, "CREATE", labelId);
        return toView(row);
    }

    @Transactional
    public LabelView updateLabel(String labelId, LabelRequest request, String operator) {
        LabelRepository.LabelRow existing = requireLabel(labelId);
        LabelRequest update = request == null ? new LabelRequest(null, null, null, null, null, null, null, null, null)
                : request;
        LabelRepository.LabelRow merged = new LabelRepository.LabelRow(
                existing.labelId(),
                update.labelName() != null ? update.labelName() : existing.labelName(),
                update.labelDesc() != null ? update.labelDesc() : existing.labelDesc(),
                update.labelType() != null ? update.labelType() : existing.labelType(),
                update.labelSourceTable() != null ? update.labelSourceTable() : existing.labelSourceTable(),
                update.dynamic() != null ? update.dynamic() : existing.dynamic(),
                update.sortOrder() != null ? update.sortOrder() : existing.sortOrder(),
                update.dateDim() != null ? update.dateDim() : existing.dateDim(),
                update.labelGroupNo() != null ? update.labelGroupNo() : existing.labelGroupNo());
        labelRepository.update(merged);
        publishLabelChanged(operator, "UPDATE", labelId);
        return toView(merged);
    }

    @Transactional
    public Map<String, Object> deleteLabel(String labelId, String operator) {
        requireLabel(labelId);
        invokeDeleteGuards(labelId, operator);
        labelRepository.delete(labelId);
        publishLabelChanged(operator, "DELETE", labelId);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("labelId", labelId);
        result.put("deleted", true);
        return result;
    }

    @Transactional
    public List<LabelView> batchAssign(BatchAssignRequest request, String operator) {
        if (request == null || request.labelIds() == null || request.labelIds().isEmpty()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "批量加标必须指定标签编号列表");
        }
        Set<String> labelIds = new LinkedHashSet<>();
        for (String labelId : request.labelIds()) {
            if (labelId != null && !labelId.isBlank()) {
                labelIds.add(labelId.trim());
            }
        }
        if (labelIds.isEmpty()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "批量加标必须指定标签编号列表");
        }
        List<LabelView> existing = new ArrayList<>();
        Set<String> found = new LinkedHashSet<>();
        for (LabelRepository.LabelRow row : labelRepository.findByIds(labelIds)) {
            existing.add(toView(row));
            found.add(row.labelId());
        }
        if (found.size() != labelIds.size()) {
            Set<String> missing = new LinkedHashSet<>(labelIds);
            missing.removeAll(found);
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "标签不存在: " + missing);
        }
        LabelRepository.BatchAssignValues values = new LabelRepository.BatchAssignValues(
                request.labelGroupNo(),
                request.labelType(),
                request.dynamic(),
                request.labelDesc(),
                request.sortOrder(),
                request.dateDim(),
                request.labelSourceTable());
        if (values.labelGroupNo() == null && values.labelType() == null && values.dynamic() == null
                && values.labelDesc() == null && values.sortOrder() == null
                && values.dateDim() == null && values.labelSourceTable() == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "批量加标至少需要一个更新字段");
        }
        labelRepository.batchAssign(labelIds, values);
        publishLabelChanged(operator, "BATCH_ASSIGN", String.join(",", labelIds));
        List<LabelView> refreshed = new ArrayList<>(existing.size());
        for (LabelRepository.LabelRow row : labelRepository.findByIds(labelIds)) {
            refreshed.add(toView(row));
        }
        return List.copyOf(refreshed);
    }

    public LabelAttributesView getLabelAttributes(String labelId, String busType) {
        requireLabel(labelId);
        List<LabelRepository.LabelParamRow> params = labelRepository.findParamsByLabelId(labelId);
        List<String> ctrlIds = new ArrayList<>();
        for (LabelRepository.LabelParamRow param : params) {
            if (param.paramCtrl() != null && !param.paramCtrl().isBlank()) {
                ctrlIds.add(param.paramCtrl());
            }
        }
        return new LabelAttributesView(
                labelId,
                labelRepository.findAttrCfgByLabelId(labelId),
                params,
                labelRepository.findParamCtrlsBySeqNos(ctrlIds),
                labelRepository.findSatFields(busType));
    }

    private LabelRepository.LabelRow requireLabel(String labelId) {
        if (labelId == null || labelId.isBlank()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "标签编号不能为空");
        }
        LabelRepository.LabelRow row = labelRepository.findById(labelId);
        if (row == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "标签不存在: " + labelId);
        }
        return row;
    }

    private void invokeDeleteGuards(String labelId, String operator) {
        for (EntityDeleteGuardExt guard : deleteGuards) {
            if (guard == null) {
                continue;
            }
            EntityDeleteGuardExt.GuardDecision decision = guard.beforeDelete(
                    new EntityDeleteGuardExt.DeleteContext(ENTITY_TYPE_LABEL, labelId, operator, TENANT_ID));
            if (decision != null && !decision.allowed()) {
                String reason = decision.reason() == null || decision.reason().isBlank()
                        ? ErrorCode.ENTITY_DELETE_BLOCKED.defaultMessage() : decision.reason();
                throw new PlatformException(ErrorCode.ENTITY_DELETE_BLOCKED, reason);
            }
        }
    }

    private void publishLabelChanged(String operator, String operation, String labelId) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("operation", operation);
        payload.put("labelId", labelId);
        payload.put("operatorId", operator);
        payload.put("affectedResources", LABEL_TABLES);
        domainEventPublisher.publishAfterCommit(new DomainEvent(
                UUID.randomUUID().toString().replace("-", ""),
                EVENT_LABEL_CHANGED,
                "MASTERDATA",
                DomainEvent.STATE_SUCCEEDED,
                TENANT_ID,
                null,
                LABEL_TABLES,
                LABEL_TABLES,
                LABEL_TABLES,
                Instant.now(),
                payload));
    }

    private static LabelView toView(LabelRepository.LabelRow row) {
        return new LabelView(
                row.labelId(),
                row.labelName(),
                row.labelDesc(),
                row.labelType(),
                row.labelSourceTable(),
                row.dynamic(),
                row.sortOrder(),
                row.dateDim());
    }

    public record LabelRequest(String labelId,
                               String labelName,
                               String labelDesc,
                               String labelType,
                               String labelSourceTable,
                               Boolean dynamic,
                               Integer sortOrder,
                               String dateDim,
                               String labelGroupNo) {
    }

    public record BatchAssignRequest(List<String> labelIds,
                                     String labelGroupNo,
                                     String labelType,
                                     Boolean dynamic,
                                     String labelDesc,
                                     Integer sortOrder,
                                     String dateDim,
                                     String labelSourceTable) {
    }

    public record LabelAttributesView(String labelId,
                                      List<LabelRepository.LabelAttrCfgRow> attrConfigs,
                                      List<LabelRepository.LabelParamRow> params,
                                      List<LabelRepository.LabelParamCtrlRow> paramControls,
                                      List<LabelRepository.LabelSatFieldRow> satFields) {
    }
}
