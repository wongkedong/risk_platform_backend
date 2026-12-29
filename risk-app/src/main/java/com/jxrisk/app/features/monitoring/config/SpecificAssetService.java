package com.jxrisk.app.features.monitoring.config;

import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.ext.api.ErrorCode;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Specific asset type service. MySQL is the single write source of truth; every committed
 * create/update publishes {@code EVENT_SPECIFIC_ASSET_CHANGED} which is consumed after
 * commit by {@link SpecificAssetCkSyncListener} to sync ClickHouse. Rolled-back
 * transactions never publish the event and therefore never sync ClickHouse.
 */
@Service
@ConditionalOnProperty(name = "features.monitoring.enabled", havingValue = "true", matchIfMissing = true)
public class SpecificAssetService {

    private final SpecificAssetRepository repository;
    private final MonitoringEventPublisher eventPublisher;

    public SpecificAssetService(SpecificAssetRepository repository,
                                MonitoringEventPublisher eventPublisher) {
        this.repository = repository;
        this.eventPublisher = eventPublisher;
    }

    public List<Map<String, Object>> list(String keyword, String finprodId) {
        List<Map<String, Object>> items = new ArrayList<>();
        for (SpecificAssetRepository.SpecificAssetRow row : repository.findList(keyword, finprodId)) {
            items.add(toView(row));
        }
        return List.copyOf(items);
    }

    public Map<String, Object> get(String specificId) {
        return toView(require(specificId));
    }

    @Transactional
    public Map<String, Object> create(SpecificAssetRequest request, String operator) {
        if (request == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "特定资产类型不能为空");
        }
        String specificId = isBlank(request.specificId())
                ? "SPA" + UUID.randomUUID().toString().replace("-", "").substring(0, 29)
                : request.specificId().trim();
        if (repository.findById(specificId) != null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "特定资产类型已存在: " + specificId);
        }
        if (request.branch() == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "分支序号不能为空");
        }
        LocalDateTime now = LocalDateTime.now();
        String user = normalizedOperator(operator);
        SpecificAssetRepository.SpecificAssetRow row = new SpecificAssetRepository.SpecificAssetRow(
                specificId,
                request.branch(),
                request.type1(), request.type2(), request.type3(), request.type4(),
                isBlank(request.finprodId()) ? null : request.finprodId().trim(),
                request.isBadasset(), request.isUnlistedequity(), request.isRegulation(),
                user, null, now, user, now,
                request.isCreditAsset(),
                isBlank(request.isFlowLimited()) ? "N" : request.isFlowLimited(),
                isBlank(request.isEarlyWithdrawals()) ? "N" : request.isEarlyWithdrawals());
        repository.insert(row);
        eventPublisher.publishSpecificAssetChanged("CREATE", specificId, user);
        return toView(row);
    }

    @Transactional
    public Map<String, Object> update(String specificId, SpecificAssetRequest request, String operator) {
        SpecificAssetRepository.SpecificAssetRow existing = require(specificId);
        if (request == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "特定资产类型不能为空");
        }
        LocalDateTime now = LocalDateTime.now();
        String user = normalizedOperator(operator);
        SpecificAssetRepository.SpecificAssetRow merged = new SpecificAssetRepository.SpecificAssetRow(
                existing.specificId(),
                request.branch() != null ? request.branch() : existing.branch(),
                pick(request.type1(), existing.type1()),
                pick(request.type2(), existing.type2()),
                pick(request.type3(), existing.type3()),
                pick(request.type4(), existing.type4()),
                pick(request.finprodId(), existing.finprodId()),
                pick(request.isBadasset(), existing.isBadasset()),
                pick(request.isUnlistedequity(), existing.isUnlistedequity()),
                pick(request.isRegulation(), existing.isRegulation()),
                existing.createUser(),
                existing.createDept(),
                existing.createTime(),
                user, now,
                pick(request.isCreditAsset(), existing.isCreditAsset()),
                pick(request.isFlowLimited(), existing.isFlowLimited()),
                pick(request.isEarlyWithdrawals(), existing.isEarlyWithdrawals()));
        repository.update(merged);
        eventPublisher.publishSpecificAssetChanged("UPDATE", existing.specificId(), user);
        return toView(merged);
    }

    private SpecificAssetRepository.SpecificAssetRow require(String specificId) {
        if (isBlank(specificId)) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "特定资产类型ID不能为空");
        }
        SpecificAssetRepository.SpecificAssetRow row = repository.findById(specificId.trim());
        if (row == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "特定资产类型不存在: " + specificId);
        }
        return row;
    }

    private static Map<String, Object> toView(SpecificAssetRepository.SpecificAssetRow row) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("specificId", row.specificId());
        map.put("branch", row.branch());
        map.put("type1", row.type1());
        map.put("type2", row.type2());
        map.put("type3", row.type3());
        map.put("type4", row.type4());
        map.put("finprodId", row.finprodId());
        map.put("isBadasset", row.isBadasset());
        map.put("isUnlistedequity", row.isUnlistedequity());
        map.put("isRegulation", row.isRegulation());
        map.put("isCreditAsset", row.isCreditAsset());
        map.put("isFlowLimited", row.isFlowLimited());
        map.put("isEarlyWithdrawals", row.isEarlyWithdrawals());
        map.put("createUser", row.createUser());
        map.put("createDept", row.createDept());
        map.put("createTime", row.createTime() == null ? null : row.createTime().toString());
        map.put("updateUser", row.updateUser());
        map.put("updateTime", row.updateTime() == null ? null : row.updateTime().toString());
        return map;
    }

    private static String normalizedOperator(String operator) {
        return isBlank(operator) ? "system" : operator.trim();
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static String pick(String requested, String existing) {
        return requested != null ? requested : existing;
    }

    public record SpecificAssetRequest(
            String specificId,
            Integer branch,
            String type1,
            String type2,
            String type3,
            String type4,
            String finprodId,
            String isBadasset,
            String isUnlistedequity,
            String isRegulation,
            String isCreditAsset,
            String isFlowLimited,
            String isEarlyWithdrawals) {
    }
}
