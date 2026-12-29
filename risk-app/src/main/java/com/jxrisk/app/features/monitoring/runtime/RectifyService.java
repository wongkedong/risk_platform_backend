package com.jxrisk.app.features.monitoring.runtime;

import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.ext.api.ErrorCode;
import com.jxrisk.ext.api.PageResult;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Rectification management service. Validates the seven non-null columns of
 * {@code li_isup_rectify} and {@code li_isup_rectify_det} (including {@code SN} and
 * {@code INPUT_TYPE}) and fills audit fields automatically before writing MySQL.
 */
@Service
@ConditionalOnProperty(name = "features.monitoring.enabled", havingValue = "true", matchIfMissing = true)
public class RectifyService {

    private final RectifyRepository repository;

    public RectifyService(RectifyRepository repository) {
        this.repository = repository;
    }

    public PageResult<Map<String, Object>> list(String keyword, int pageNo, int pageSize) {
        int safePage = Math.max(1, pageNo);
        int safeSize = Math.max(1, Math.min(200, pageSize));
        long total = repository.countRectify(keyword);
        List<RectifyRepository.RectifyRow> rows = repository.findRectifyPage(
                keyword, (safePage - 1) * safeSize, safeSize);
        List<Map<String, Object>> items = new ArrayList<>();
        for (RectifyRepository.RectifyRow row : rows) {
            items.add(toView(row));
        }
        return PageResult.of(items, total, safePage, safeSize);
    }

    public Map<String, Object> get(String seqNo) {
        return toView(requireRectify(seqNo));
    }

    @Transactional
    public Map<String, Object> create(RectifyRequest request, String operator) {
        if (request == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "整改信息不能为空");
        }
        String seqNo = isBlank(request.seqNo())
                ? "REC" + UUID.randomUUID().toString().replace("-", "").substring(0, 29)
                : request.seqNo().trim();
        if (repository.findRectify(seqNo) != null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "整改流水号已存在: " + seqNo);
        }
        String rectifyId = isBlank(request.rectifyId()) ? seqNo : request.rectifyId().trim();
        String inputType = requireText(request.inputType(), "导入方式(INPUT_TYPE)不能为空");
        String name = isBlank(request.rectifyName()) ? rectifyId : request.rectifyName().trim();
        LocalDateTime now = LocalDateTime.now();
        String user = normalizedOperator(operator);
        RectifyRepository.RectifyRow row = new RectifyRepository.RectifyRow(
                seqNo, rectifyId, name, user, now, user, now, inputType);
        repository.insertRectify(row);
        if (request.details() != null) {
            for (RectifyDetailRequest detail : request.details()) {
                addDetailInternal(row, detail, user, now);
            }
        }
        return toView(row);
    }

    @Transactional
    public Map<String, Object> update(String seqNo, RectifyRequest request, String operator) {
        RectifyRepository.RectifyRow existing = requireRectify(seqNo);
        if (request == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "整改信息不能为空");
        }
        String updateUser = normalizedOperator(operator);
        LocalDateTime now = LocalDateTime.now();
        RectifyRepository.RectifyRow merged = new RectifyRepository.RectifyRow(
                existing.seqNo(),
                isBlank(request.rectifyId()) ? existing.rectifyId() : request.rectifyId().trim(),
                isBlank(request.rectifyName()) ? existing.rectifyName() : request.rectifyName().trim(),
                existing.createUser(),
                existing.createTime(),
                updateUser,
                now,
                isBlank(request.inputType()) ? existing.inputType() : request.inputType().trim());
        repository.updateRectify(merged);
        return toView(merged);
    }

    @Transactional
    public Map<String, Object> addDetail(String seqNo, RectifyDetailRequest request, String operator) {
        RectifyRepository.RectifyRow main = requireRectify(seqNo);
        if (request == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "整改明细不能为空");
        }
        LocalDateTime now = LocalDateTime.now();
        String user = normalizedOperator(operator);
        RectifyRepository.RectifyDetailRow detail = addDetailInternal(main, request, user, now);
        return toDetailView(detail);
    }

    private RectifyRepository.RectifyDetailRow addDetailInternal(RectifyRepository.RectifyRow main,
                                                                 RectifyDetailRequest request,
                                                                 String user, LocalDateTime now) {
        if (request == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "整改明细不能为空");
        }
        String sn = requireText(request.sn(), "整改明细序号(SN)不能为空");
        String inputType = requireText(request.inputType(), "导入方式(INPUT_TYPE)不能为空");
        String seqNo = isBlank(request.seqNo())
                ? "RED" + UUID.randomUUID().toString().replace("-", "").substring(0, 29)
                : request.seqNo().trim();
        if (repository.findDetail(seqNo) != null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "整改明细流水号已存在: " + seqNo);
        }
        String rectifyId = isBlank(request.rectifyId()) ? main.rectifyId() : request.rectifyId().trim();
        RectifyRepository.RectifyDetailRow row = new RectifyRepository.RectifyDetailRow(
                seqNo, sn, rectifyId, request.issueType(), request.issueSource(), request.issueText(),
                request.rectifyPlan(), parseDate(request.rectifyStartDate()),
                parseDate(request.rectifyEndDate()), request.rectifyPlanImpl(), request.isRectify(),
                request.rectifyContact(), request.proofMaterial(), request.evaluateSec(),
                request.isRecognized(), request.supervisionOption(),
                user, now, user, now, inputType);
        repository.insertDetail(row);
        return row;
    }

    public List<Map<String, Object>> listReminds(String eventStatus, String remindUser,
                                                 String remindDept, String keyword) {
        List<Map<String, Object>> items = new ArrayList<>();
        for (RectifyRepository.RemindRow row
                : repository.findReminds(eventStatus, remindUser, remindDept, keyword)) {
            items.add(toRemindView(row));
        }
        return List.copyOf(items);
    }

    @Transactional
    public Map<String, Object> createRemind(RemindRequest request, String operator) {
        if (request == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "待办提醒不能为空");
        }
        String id = isBlank(request.id())
                ? "RMD" + UUID.randomUUID().toString().replace("-", "").substring(0, 29)
                : request.id().trim();
        String event = requireText(request.remindEvent(), "待办事项不能为空");
        String user = requireText(request.remindUser(), "待办人员不能为空");
        String dept = requireText(request.remindDept(), "待办部门不能为空");
        String status = requireText(request.eventStatus(), "事项状态不能为空");
        String inputType = requireText(request.inputType(), "导入类型不能为空");
        LocalDateTime now = LocalDateTime.now();
        String operatorUser = normalizedOperator(operator);
        RectifyRepository.RemindRow row = new RectifyRepository.RemindRow(
                null, id, event, user, dept, status,
                operatorUser, request.createDept(), now, operatorUser, now, inputType);
        repository.insertRemind(row);
        return toRemindView(row);
    }

    private RectifyRepository.RectifyRow requireRectify(String seqNo) {
        if (isBlank(seqNo)) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "整改流水号不能为空");
        }
        RectifyRepository.RectifyRow row = repository.findRectify(seqNo.trim());
        if (row == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "整改记录不存在: " + seqNo);
        }
        return row;
    }

    private Map<String, Object> toView(RectifyRepository.RectifyRow row) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("seqNo", row.seqNo());
        map.put("rectifyId", row.rectifyId());
        map.put("rectifyName", row.rectifyName());
        map.put("inputType", row.inputType());
        map.put("createUser", row.createUser());
        map.put("createTime", row.createTime() == null ? null : row.createTime().toString());
        map.put("updateUser", row.updateUser());
        map.put("updateTime", row.updateTime() == null ? null : row.updateTime().toString());
        List<Map<String, Object>> details = new ArrayList<>();
        for (RectifyRepository.RectifyDetailRow detail : repository.findDetails(row.rectifyId())) {
            details.add(toDetailView(detail));
        }
        map.put("details", details);
        return map;
    }

    private static Map<String, Object> toDetailView(RectifyRepository.RectifyDetailRow row) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("seqNo", row.seqNo());
        map.put("sn", row.sn());
        map.put("rectifyId", row.rectifyId());
        map.put("issueType", row.issueType());
        map.put("issueSource", row.issueSource());
        map.put("issueText", row.issueText());
        map.put("rectifyPlan", row.rectifyPlan());
        map.put("rectifyStartDate", row.rectifyStartDate() == null ? null : row.rectifyStartDate().toString());
        map.put("rectifyEndDate", row.rectifyEndDate() == null ? null : row.rectifyEndDate().toString());
        map.put("rectifyPlanImpl", row.rectifyPlanImpl());
        map.put("isRectify", row.isRectify());
        map.put("rectifyContact", row.rectifyContact());
        map.put("proofMaterial", row.proofMaterial());
        map.put("evaluateSec", row.evaluateSec());
        map.put("isRecognized", row.isRecognized());
        map.put("supervisionOption", row.supervisionOption());
        map.put("inputType", row.inputType());
        map.put("createUser", row.createUser());
        map.put("createTime", row.createTime() == null ? null : row.createTime().toString());
        map.put("updateUser", row.updateUser());
        map.put("updateTime", row.updateTime() == null ? null : row.updateTime().toString());
        return map;
    }

    private static Map<String, Object> toRemindView(RectifyRepository.RemindRow row) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("primaryKeyId", row.primaryKeyId());
        map.put("id", row.id());
        map.put("remindEvent", row.remindEvent());
        map.put("remindUser", row.remindUser());
        map.put("remindDept", row.remindDept());
        map.put("eventStatus", row.eventStatus());
        map.put("createUser", row.createUser());
        map.put("createDept", row.createDept());
        map.put("createTime", row.createTime() == null ? null : row.createTime().toString());
        map.put("updateUser", row.updateUser());
        map.put("updateTime", row.updateTime() == null ? null : row.updateTime().toString());
        map.put("inputType", row.inputType());
        return map;
    }

    private static LocalDate parseDate(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String text = value.trim();
        try {
            return LocalDate.parse(text);
        } catch (DateTimeParseException ignored) {
            try {
                return LocalDateTime.parse(text).toLocalDate();
            } catch (DateTimeParseException ignoredAgain) {
                if (text.length() >= 10) {
                    return LocalDate.parse(text.substring(0, 10));
                }
                throw new PlatformException(ErrorCode.INVALID_PARAMETER, "非法日期格式: " + value);
            }
        }
    }

    private static String requireText(String value, String message) {
        if (isBlank(value)) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, message);
        }
        return value.trim();
    }

    private static String normalizedOperator(String operator) {
        return isBlank(operator) ? "system" : operator.trim();
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    public record RectifyRequest(
            String seqNo,
            String rectifyId,
            String rectifyName,
            String inputType,
            List<RectifyDetailRequest> details) {
    }

    public record RectifyDetailRequest(
            String seqNo,
            String sn,
            String rectifyId,
            String issueType,
            String issueSource,
            String issueText,
            String rectifyPlan,
            String rectifyStartDate,
            String rectifyEndDate,
            String rectifyPlanImpl,
            String isRectify,
            String rectifyContact,
            String proofMaterial,
            String evaluateSec,
            String isRecognized,
            String supervisionOption,
            String inputType) {
    }

    public record RemindRequest(
            String id,
            String remindEvent,
            String remindUser,
            String remindDept,
            String eventStatus,
            String createDept,
            String inputType) {
    }
}
