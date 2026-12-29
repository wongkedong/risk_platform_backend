package com.jxrisk.app.features.masterdata.classinfo;

import com.jxdatamid.spi.infra.CacheEnvelope;
import com.jxdatamid.spi.infra.ResultCacheSpi;
import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.app.platform.cache.CacheKeyBuilder;
import com.jxrisk.app.platform.event.DomainEventPublisher;
import com.jxrisk.ext.api.DomainEvent;
import com.jxrisk.ext.api.EntityDeleteGuardExt;
import com.jxrisk.ext.api.ErrorCode;
import com.jxrisk.ext.api.masterdata.ClassNodeView;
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
 * Classification rule ({@code classinfo}) service. Owns all writes to {@code cjc_class_*}
 * tables, caches the class tree in the unified cache (TTL 15 minutes) and publishes
 * {@code MASTERDATA_CLASS_CHANGED} after transaction commits.
 */
@Service
public class ClassInfoService {

    public static final String EVENT_CLASS_CHANGED = "MASTERDATA_CLASS_CHANGED";
    public static final String ENTITY_TYPE_CLASS = "CLASS";
    public static final String ENTITY_TYPE_CLASS_RULE = "CLASS_RULE";
    public static final long CLASS_TREE_TTL_SECONDS = 900L;

    private static final String TENANT_ID = "default";
    private static final String DOMAIN = "masterdata";
    private static final String CACHE_NAME = "class";
    private static final String SCOPE = "tree";
    private static final List<String> CLASS_TABLES = List.of(
            "cjc_class_info", "cjc_class_astrule", "cjc_class_astrule_logic", "cjc_class_astrule_sql");

    private final ClassInfoRepository classInfoRepository;
    private final ClassRuleRepository classRuleRepository;
    private final List<EntityDeleteGuardExt> deleteGuards;
    private final ResultCacheSpi cache;
    private final DomainEventPublisher domainEventPublisher;

    public ClassInfoService(ClassInfoRepository classInfoRepository,
                            ClassRuleRepository classRuleRepository,
                            List<EntityDeleteGuardExt> deleteGuards,
                            ResultCacheSpi cache,
                            DomainEventPublisher domainEventPublisher) {
        this.classInfoRepository = classInfoRepository;
        this.classRuleRepository = classRuleRepository;
        this.deleteGuards = deleteGuards == null ? List.of() : List.copyOf(deleteGuards);
        this.cache = cache;
        this.domainEventPublisher = domainEventPublisher;
    }

    public List<ClassNodeView> getClassTree(String rootCode) {
        String normalizedRoot = rootCode == null || rootCode.isBlank() ? "" : rootCode.trim();
        String key = cacheKey(normalizedRoot);
        Map<String, Object> params = normalizedRoot.isEmpty() ? Map.of() : Map.of("rootCode", normalizedRoot);
        CacheEnvelope template = new CacheEnvelope(
                key,
                TENANT_ID,
                CacheKeyBuilder.DEFAULT_NAMESPACE_VERSION,
                TENANT_ID,
                DOMAIN,
                CACHE_NAME,
                SCOPE,
                CacheKeyBuilder.LATEST,
                normalizedRoot.isEmpty() ? "_" : normalizedRoot,
                List.of(),
                List.of("cjc_class_info", "class_tree"),
                List.of("cjc_class_info"),
                CacheKeyBuilder.paramDigest(params),
                Instant.now(),
                CLASS_TREE_TTL_SECONDS,
                "1",
                cache.currentEpoch(TENANT_ID),
                null);
        CacheEnvelope envelope = cache.getOrCompute(key, template, CLASS_TREE_TTL_SECONDS,
                () -> buildTree(normalizedRoot));
        Object payload = envelope.payload();
        if (payload instanceof List<?> list) {
            List<ClassNodeView> result = new ArrayList<>(list.size());
            for (Object item : list) {
                if (item instanceof ClassNodeView node) {
                    result.add(node);
                }
            }
            return List.copyOf(result);
        }
        return List.of();
    }

    public static String cacheKey(String rootCode) {
        String normalizedRoot = rootCode == null || rootCode.isBlank() ? "" : rootCode.trim();
        Map<String, Object> params = normalizedRoot.isEmpty() ? Map.of() : Map.of("rootCode", normalizedRoot);
        return CacheKeyBuilder.build(TENANT_ID, DOMAIN, CACHE_NAME, SCOPE,
                CacheKeyBuilder.LATEST, normalizedRoot.isEmpty() ? "_" : normalizedRoot, params);
    }

    @Transactional
    public ClassNodeView createClass(ClassNodeRequest request, String operator) {
        if (request == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "分类节点不能为空");
        }
        String code = request.code() == null || request.code().isBlank()
                ? "CLS" + UUID.randomUUID().toString().replace("-", "").substring(0, 29)
                : request.code().trim();
        if (code.length() > 32) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "分类编码长度不能超过 32");
        }
        if (classInfoRepository.findNodeByCode(code) != null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "分类编码已存在: " + code);
        }
        String parentCode = normalizeParent(request.parentCode());
        int level = request.level() == null ? resolveLevel(parentCode) : request.level();
        ClassInfoRepository.ClassNodeRow row = new ClassInfoRepository.ClassNodeRow(
                code,
                parentCode,
                request.name(),
                request.typeCode() == null ? 1 : request.typeCode(),
                level,
                request.orderNo() == null ? 0 : request.orderNo(),
                request.active() == null || request.active());
        classInfoRepository.insertNode(row, operator);
        publishClassChanged(operator, "CREATE", code);
        return toView(row, List.of());
    }

    @Transactional
    public ClassNodeView updateClass(String code, ClassNodeRequest request, String operator) {
        ClassInfoRepository.ClassNodeRow existing = requireNode(code);
        String parentCode = request != null && request.parentCode() != null
                ? normalizeParent(request.parentCode())
                : existing.parentCode();
        String name = request != null && request.name() != null ? request.name() : existing.name();
        Integer typeCode = request != null && request.typeCode() != null
                ? request.typeCode() : existing.typeCode();
        Integer level = request != null && request.level() != null
                ? request.level()
                : (request != null && request.parentCode() != null ? resolveLevel(parentCode) : existing.level());
        Integer orderNo = request != null && request.orderNo() != null
                ? request.orderNo() : existing.orderNo();
        boolean active = request != null && request.active() != null
                ? request.active() : existing.active();
        ClassInfoRepository.ClassNodeRow updated = new ClassInfoRepository.ClassNodeRow(
                existing.code(), parentCode, name, typeCode, level, orderNo, active);
        classInfoRepository.updateNode(updated, operator);
        publishClassChanged(operator, "UPDATE", code);
        return toView(updated, List.of());
    }

    @Transactional
    public Map<String, Object> deleteClass(String code, String operator) {
        ClassInfoRepository.ClassNodeRow existing = requireNode(code);
        if (!existing.active()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "分类节点不存在: " + code);
        }
        invokeDeleteGuards(ENTITY_TYPE_CLASS, code, operator);
        classInfoRepository.deactivateNode(code, operator);
        publishClassChanged(operator, "DELETE", code);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("code", code);
        result.put("deleted", true);
        return result;
    }

    public ClassRulesView getClassRules(String code) {
        List<ClassRuleRepository.ClassAstRuleRow> rules = classRuleRepository.findRulesByClassCode(code);
        ClassRuleRepository.ClassRuleLogicRow logic = classRuleRepository.findLogicByClassCode(code);
        ClassRuleRepository.ClassRuleSqlRow sql = classRuleRepository.findSqlByClassCode(code);
        List<ClassRuleView> ruleViews = new ArrayList<>(rules.size());
        for (ClassRuleRepository.ClassAstRuleRow rule : rules) {
            ruleViews.add(new ClassRuleView(
                    rule.ruleCode(), rule.classCode(), rule.ruleType(), rule.fieldCode(),
                    rule.mtdCode(), rule.mtdParams(), rule.ruleOrder(), rule.ruleTitle(), rule.groupId()));
        }
        return new ClassRulesView(
                code,
                List.copyOf(ruleViews),
                logic == null ? null : logic.ruleLogic(),
                logic == null ? null : logic.ruleMapedLogic(),
                sql == null ? null : sql.sqlText(),
                sql == null ? null : sql.topClassCode(),
                sql == null ? null : sql.btnClassCode(),
                sql == null ? null : sql.typeNames());
    }

    @Transactional
    public ClassRulesView saveClassRules(String code, RuleUpdateRequest request, String operator) {
        requireNode(code);
        RuleUpdateRequest update = request == null ? new RuleUpdateRequest(List.of(), null, null, null, null, null, null)
                : request;

        List<ClassRuleRepository.ClassAstRuleRow> existingRules =
                classRuleRepository.findRulesByClassCode(code);
        for (ClassRuleRepository.ClassAstRuleRow existing : existingRules) {
            invokeDeleteGuards(ENTITY_TYPE_CLASS_RULE, existing.ruleCode(), operator);
        }
        classRuleRepository.deleteRulesByClassCode(code);

        List<ClassRuleRequest> requestedRules = update.rules() == null ? List.of() : update.rules();
        int index = 0;
        for (ClassRuleRequest requested : requestedRules) {
            if (requested == null) {
                continue;
            }
            String ruleCode = requested.ruleCode() == null || requested.ruleCode().isBlank()
                    ? "R" + UUID.randomUUID().toString().replace("-", "").substring(0, 31)
                    : requested.ruleCode().trim();
            ClassRuleRepository.ClassAstRuleRow row = new ClassRuleRepository.ClassAstRuleRow(
                    ruleCode,
                    code,
                    requested.ruleType(),
                    requested.fieldCode(),
                    requested.mtdCode(),
                    requested.mtdParams(),
                    requested.ruleOrder() == null ? index : requested.ruleOrder(),
                    requested.ruleTitle(),
                    requested.groupId());
            classRuleRepository.insertRule(row, operator);
            index++;
        }

        ClassRuleRepository.ClassRuleLogicRow existingLogic =
                classRuleRepository.findLogicByClassCode(code);
        if (update.ruleLogic() != null || update.ruleMapedLogic() != null) {
            String ruleLogic = update.ruleLogic() != null
                    ? update.ruleLogic()
                    : (existingLogic == null ? null : existingLogic.ruleLogic());
            String ruleMapedLogic = update.ruleMapedLogic() != null
                    ? update.ruleMapedLogic()
                    : (existingLogic == null ? null : existingLogic.ruleMapedLogic());
            classRuleRepository.upsertLogic(code, ruleLogic, ruleMapedLogic, operator);
        }
        if (update.sqlText() != null) {
            String topCode = update.topClassCode() == null || update.topClassCode().isBlank()
                    ? code : update.topClassCode().trim();
            String btnCode = update.btnClassCode() == null || update.btnClassCode().isBlank()
                    ? code : update.btnClassCode().trim();
            classRuleRepository.upsertSql(topCode, btnCode, update.typeNames(), update.sqlText());
        }
        publishClassChanged(operator, "RULE_UPDATE", code);
        return getClassRules(code);
    }

    public ClassMappingsView getClassMappings(String code, String userId) {
        requireNode(code);
        return new ClassMappingsView(
                code,
                classInfoRepository.findInfoMapsByClassCode(code),
                classInfoRepository.findDataRolesByClassCode(code),
                classInfoRepository.findDataUsers(userId),
                classInfoRepository.findReportMapsByClassCode(code),
                classInfoRepository.findFieldMappers(null));
    }

    public List<ClassInfoRepository.FieldMapperRow> getFieldMappers(String tableCode) {
        return classInfoRepository.findFieldMappers(tableCode);
    }

    private ClassInfoRepository.ClassNodeRow requireNode(String code) {
        if (code == null || code.isBlank()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "分类编码不能为空");
        }
        ClassInfoRepository.ClassNodeRow node = classInfoRepository.findNodeByCode(code);
        if (node == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "分类节点不存在: " + code);
        }
        return node;
    }

    private String normalizeParent(String parentCode) {
        if (parentCode == null || parentCode.isBlank() || "0".equals(parentCode.trim())) {
            return null;
        }
        return parentCode.trim();
    }

    private int resolveLevel(String parentCode) {
        if (parentCode == null) {
            return 0;
        }
        ClassInfoRepository.ClassNodeRow parent = classInfoRepository.findNodeByCode(parentCode);
        if (parent == null || !parent.active()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "父节点不存在: " + parentCode);
        }
        return (parent.level() == null ? 0 : parent.level()) + 1;
    }

    private void invokeDeleteGuards(String entityType, String entityId, String operator) {
        for (EntityDeleteGuardExt guard : deleteGuards) {
            if (guard == null) {
                continue;
            }
            EntityDeleteGuardExt.GuardDecision decision = guard.beforeDelete(
                    new EntityDeleteGuardExt.DeleteContext(entityType, entityId, operator, TENANT_ID));
            if (decision != null && !decision.allowed()) {
                String reason = decision.reason() == null || decision.reason().isBlank()
                        ? ErrorCode.ENTITY_DELETE_BLOCKED.defaultMessage() : decision.reason();
                throw new PlatformException(ErrorCode.ENTITY_DELETE_BLOCKED, reason);
            }
        }
    }

    private void publishClassChanged(String operator, String operation, String code) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("operation", operation);
        payload.put("code", code);
        payload.put("operatorId", operator);
        payload.put("affectedResources", CLASS_TABLES);
        domainEventPublisher.publishAfterCommit(new DomainEvent(
                UUID.randomUUID().toString().replace("-", ""),
                EVENT_CLASS_CHANGED,
                "MASTERDATA",
                DomainEvent.STATE_SUCCEEDED,
                TENANT_ID,
                null,
                CLASS_TABLES,
                CLASS_TABLES,
                CLASS_TABLES,
                Instant.now(),
                payload));
    }

    private List<ClassNodeView> buildTree(String rootCode) {
        List<ClassInfoRepository.ClassNodeRow> rows = classInfoRepository.findActiveNodes();
        Map<String, ClassInfoRepository.ClassNodeRow> byCode = new LinkedHashMap<>();
        for (ClassInfoRepository.ClassNodeRow row : rows) {
            if (row.code() == null || row.code().isBlank()) {
                continue;
            }
            byCode.putIfAbsent(row.code(), row);
        }
        Map<String, List<ClassInfoRepository.ClassNodeRow>> childrenByParent = new LinkedHashMap<>();
        List<ClassInfoRepository.ClassNodeRow> roots = new ArrayList<>();
        for (ClassInfoRepository.ClassNodeRow row : byCode.values()) {
            String parent = row.parentCode();
            if (parent == null || parent.isBlank() || "0".equals(parent.trim())
                    || parent.equals(row.code()) || !byCode.containsKey(parent)) {
                roots.add(row);
            } else {
                childrenByParent.computeIfAbsent(parent, k -> new ArrayList<>()).add(row);
            }
        }
        List<ClassInfoRepository.ClassNodeRow> startNodes;
        if (rootCode == null || rootCode.isBlank()) {
            startNodes = roots;
        } else {
            ClassInfoRepository.ClassNodeRow target = byCode.get(rootCode.trim());
            startNodes = target == null ? List.of() : List.of(target);
        }
        Set<String> visited = new LinkedHashSet<>();
        List<ClassNodeView> result = new ArrayList<>();
        for (ClassInfoRepository.ClassNodeRow start : startNodes) {
            result.add(toTreeView(start, childrenByParent, visited));
        }
        return List.copyOf(result);
    }

    private ClassNodeView toTreeView(ClassInfoRepository.ClassNodeRow row,
                                     Map<String, List<ClassInfoRepository.ClassNodeRow>> childrenByParent,
                                     Set<String> visited) {
        if (!visited.add(row.code())) {
            return toView(row, List.of());
        }
        List<ClassNodeView> children = new ArrayList<>();
        for (ClassInfoRepository.ClassNodeRow child : childrenByParent.getOrDefault(row.code(), List.of())) {
            if (visited.contains(child.code())) {
                continue;
            }
            children.add(toTreeView(child, childrenByParent, visited));
        }
        return toView(row, children);
    }

    private static ClassNodeView toView(ClassInfoRepository.ClassNodeRow row, List<ClassNodeView> children) {
        return new ClassNodeView(
                row.code(),
                row.parentCode(),
                row.name(),
                row.typeCode(),
                row.level(),
                row.orderNo(),
                row.active(),
                children);
    }

    public record ClassNodeRequest(String code,
                                   String parentCode,
                                   String name,
                                   Integer typeCode,
                                   Integer level,
                                   Integer orderNo,
                                   Boolean active) {
    }

    public record ClassRuleRequest(String ruleCode,
                                   String ruleType,
                                   String fieldCode,
                                   String mtdCode,
                                   String mtdParams,
                                   Integer ruleOrder,
                                   String ruleTitle,
                                   String groupId) {
    }

    public record RuleUpdateRequest(List<ClassRuleRequest> rules,
                                    String ruleLogic,
                                    String ruleMapedLogic,
                                    String sqlText,
                                    String topClassCode,
                                    String btnClassCode,
                                    String typeNames) {
    }

    public record ClassRuleView(String ruleCode,
                                String classCode,
                                String ruleType,
                                String fieldCode,
                                String mtdCode,
                                String mtdParams,
                                Integer ruleOrder,
                                String ruleTitle,
                                String groupId) {
    }

    public record ClassRulesView(String classCode,
                                 List<ClassRuleView> rules,
                                 String ruleLogic,
                                 String ruleMapedLogic,
                                 String sqlText,
                                 String topClassCode,
                                 String btnClassCode,
                                 String typeNames) {
    }

    public record ClassMappingsView(String classCode,
                                    List<ClassInfoRepository.ClassInfoMapRow> infoMaps,
                                    List<ClassInfoRepository.DataRoleRow> dataRoles,
                                    List<ClassInfoRepository.DataUserRow> dataUsers,
                                    List<ClassInfoRepository.ReportMapRow> reportMaps,
                                    List<ClassInfoRepository.FieldMapperRow> fieldMappers) {
    }
}
