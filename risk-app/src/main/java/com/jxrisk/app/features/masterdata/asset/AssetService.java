package com.jxrisk.app.features.masterdata.asset;

import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.app.platform.event.DomainEventPublisher;
import com.jxrisk.ext.api.DomainEvent;
import com.jxrisk.ext.api.EntityDeleteGuardExt;
import com.jxrisk.ext.api.ErrorCode;
import com.jxrisk.ext.api.PageResult;
import com.jxrisk.ext.api.masterdata.AssetSummary;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Asset master-data service. Owns writes to {@code dwd_ast_info} and
 * {@code dwd_ast_open_plan} and publishes {@code MASTERDATA_ASSET_CHANGED} after commit.
 */
@Service
public class AssetService {

    public static final String EVENT_ASSET_CHANGED = "MASTERDATA_ASSET_CHANGED";
    public static final String ENTITY_TYPE_ASSET = "ASSET";

    private static final String TENANT_ID = "default";
    private static final List<String> ASSET_TABLES = List.of("dwd_ast_info", "dwd_ast_open_plan");
    private static final List<String> REDEMPTION_TABLES = List.of("dwd_ast_open_plan");

    private final AssetRepository assetRepository;
    private final AssetRedemptionRepository redemptionRepository;
    private final List<EntityDeleteGuardExt> deleteGuards;
    private final DomainEventPublisher domainEventPublisher;

    public AssetService(AssetRepository assetRepository,
                        AssetRedemptionRepository redemptionRepository,
                        List<EntityDeleteGuardExt> deleteGuards,
                        DomainEventPublisher domainEventPublisher) {
        this.assetRepository = assetRepository;
        this.redemptionRepository = redemptionRepository;
        this.deleteGuards = deleteGuards == null ? List.of() : List.copyOf(deleteGuards);
        this.domainEventPublisher = domainEventPublisher;
    }

    public PageResult<AssetView> pageAssets(String keyword, int pageNo, int pageSize) {
        int safePageNo = Math.max(1, pageNo);
        int safePageSize = Math.max(1, Math.min(200, pageSize));
        long total = assetRepository.count(keyword);
        int offset = (safePageNo - 1) * safePageSize;
        List<AssetRepository.AssetRow> rows = assetRepository.findPage(keyword, offset, safePageSize);
        List<AssetView> items = new ArrayList<>(rows.size());
        for (AssetRepository.AssetRow row : rows) {
            items.add(toView(row));
        }
        return PageResult.of(items, total, safePageNo, safePageSize);
    }

    public AssetView getAsset(String secId, LocalDate bizDate) {
        return toView(requireAsset(secId, bizDate));
    }

    @Transactional
    public AssetView createAsset(AssetRequest request, String operator) {
        if (request == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "标的信息不能为空");
        }
        String secId = request.secId() == null || request.secId().isBlank()
                ? "SEC" + UUID.randomUUID().toString().replace("-", "").substring(0, 29)
                : request.secId().trim();
        if (secId.length() > 64) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "标的代码长度不能超过 64");
        }
        LocalDate startDate = request.startDate() == null ? LocalDate.now() : request.startDate();
        if (assetRepository.findById(secId, startDate) != null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "标的代码已存在: " + secId);
        }
        LocalDateTime now = LocalDateTime.now();
        AssetRepository.AssetRow row = fromRequest(secId, startDate, request, null, operator, now);
        assetRepository.insert(row, operator);
        publishAssetChanged(operator, "CREATE", secId, startDate, ASSET_TABLES);
        return toView(row);
    }

    @Transactional
    public AssetView updateAsset(String secId, AssetRequest request, String operator) {
        if (secId == null || secId.isBlank()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "标的代码不能为空");
        }
        LocalDate lookupDate = request != null && request.startDate() != null
                ? request.startDate() : LocalDate.now();
        AssetRepository.AssetRow existing = requireAsset(secId, lookupDate);
        AssetRequest update = request == null ? emptyRequest() : request;
        LocalDate startDate = existing.startDate() == null ? LocalDate.now() : existing.startDate();
        LocalDateTime now = LocalDateTime.now();
        AssetRepository.AssetRow merged = fromRequest(secId, startDate, update, existing, operator, now);
        assetRepository.update(merged, operator);
        publishAssetChanged(operator, "UPDATE", secId, startDate, ASSET_TABLES);
        return toView(merged);
    }

    @Transactional
    public Map<String, Object> deleteAsset(String secId, LocalDate bizDate, String operator) {
        AssetRepository.AssetRow existing = requireAsset(secId, bizDate);
        invokeDeleteGuards(secId, operator);
        assetRepository.delete(secId, existing.startDate());
        publishAssetChanged(operator, "DELETE", secId, existing.startDate(), ASSET_TABLES);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("secId", secId);
        result.put("deleted", true);
        return result;
    }

    public List<AssetRedemptionRepository.RedemptionRow> listRedemptions(String secId) {
        requireAsset(secId, null);
        return redemptionRepository.findBySecId(secId);
    }

    @Transactional
    public List<AssetRedemptionRepository.RedemptionRow> addRedemption(String secId,
                                                                       RedemptionRequest request,
                                                                       String operator) {
        if (request == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "赎回计划不能为空");
        }
        AssetRepository.AssetRow asset = requireAsset(secId, null);
        LocalDate bizDate = request.raiseStartDate() != null
                ? request.raiseStartDate() : asset.startDate();
        LocalDateTime now = LocalDateTime.now();
        AssetRedemptionRepository.RedemptionRow row = new AssetRedemptionRepository.RedemptionRow(
                request.seqNo(),
                secId,
                request.openType(),
                request.raiseStartDate(),
                request.raiseEndDate(),
                request.vdate(),
                request.tropFundNextOpenDate(),
                request.inputType(),
                operator,
                now,
                operator,
                now);
        redemptionRepository.upsert(row, operator);
        publishAssetChanged(operator, "REDEMPTION_UPSERT", secId, bizDate, REDEMPTION_TABLES);
        return redemptionRepository.findBySecId(secId);
    }

    public List<AssetSummary> findSummaries(Collection<String> secIds, LocalDate bizDate) {
        if (secIds == null || secIds.isEmpty()) {
            return List.of();
        }
        LocalDate effectiveDate = bizDate == null ? LocalDate.now() : bizDate;
        List<AssetRepository.AssetRow> rows = assetRepository.findByIds(secIds, effectiveDate);
        List<AssetSummary> summaries = new ArrayList<>(rows.size());
        for (AssetRepository.AssetRow row : rows) {
            summaries.add(new AssetSummary(
                    row.secId(),
                    row.secName(),
                    row.secAbbr(),
                    row.secType(),
                    row.secType2(),
                    row.secType3(),
                    row.ccy(),
                    row.customerName(),
                    row.tradeMarket(),
                    row.riskRating(),
                    row.startDate(),
                    row.mdate() != null ? row.mdate() : row.endDate()));
        }
        return List.copyOf(summaries);
    }

    private AssetRepository.AssetRow requireAsset(String secId, LocalDate bizDate) {
        if (secId == null || secId.isBlank()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "标的代码不能为空");
        }
        AssetRepository.AssetRow row = assetRepository.findById(secId.trim(), bizDate);
        if (row == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "标的不存在: " + secId);
        }
        return row;
    }

    private void invokeDeleteGuards(String secId, String operator) {
        for (EntityDeleteGuardExt guard : deleteGuards) {
            if (guard == null) {
                continue;
            }
            EntityDeleteGuardExt.GuardDecision decision = guard.beforeDelete(
                    new EntityDeleteGuardExt.DeleteContext(ENTITY_TYPE_ASSET, secId, operator, TENANT_ID));
            if (decision != null && !decision.allowed()) {
                String reason = decision.reason() == null || decision.reason().isBlank()
                        ? ErrorCode.ENTITY_DELETE_BLOCKED.defaultMessage() : decision.reason();
                throw new PlatformException(ErrorCode.ENTITY_DELETE_BLOCKED, reason);
            }
        }
    }

    private void publishAssetChanged(String operator, String operation, String secId,
                                     LocalDate bizDate, List<String> tables) {
        String date = (bizDate == null ? LocalDate.now() : bizDate).toString();
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("operation", operation);
        payload.put("secId", secId);
        payload.put("operatorId", operator);
        payload.put("affectedResources", tables);
        payload.put("affectedBizDates", List.of(date));
        domainEventPublisher.publishAfterCommit(new DomainEvent(
                UUID.randomUUID().toString().replace("-", ""),
                EVENT_ASSET_CHANGED,
                "MASTERDATA",
                DomainEvent.STATE_SUCCEEDED,
                TENANT_ID,
                date,
                tables,
                tables,
                tables,
                Instant.now(),
                payload));
    }

    private static AssetRequest emptyRequest() {
        return new AssetRequest(null, null, null, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null, null, null, null, null, null,
                null, null, null, null, null);
    }

    private static AssetRepository.AssetRow fromRequest(String secId,
                                                        LocalDate startDate,
                                                        AssetRequest request,
                                                        AssetRepository.AssetRow existing,
                                                        String operator,
                                                        LocalDateTime now) {
        return new AssetRepository.AssetRow(
                secId,
                pick(request.secName(), existing == null ? null : existing.secName()),
                pick(request.secAbbr(), existing == null ? null : existing.secAbbr()),
                pick(request.secType(), existing == null ? null : existing.secType()),
                pick(request.secType2(), existing == null ? null : existing.secType2()),
                pick(request.secType3(), existing == null ? null : existing.secType3()),
                pick(request.ccy(), existing == null ? null : existing.ccy()),
                pick(request.customerName(), existing == null ? null : existing.customerName()),
                pick(request.tradeMarket(), existing == null ? null : existing.tradeMarket()),
                pick(request.riskRating(), existing == null ? null : existing.riskRating()),
                existing == null ? startDate : existing.startDate(),
                request.endDate() != null ? request.endDate() : existing == null ? null : existing.endDate(),
                request.vdate() != null ? request.vdate() : existing == null ? null : existing.vdate(),
                request.mdate() != null ? request.mdate() : existing == null ? null : existing.mdate(),
                pick(request.marketId(), existing == null ? null : existing.marketId()),
                pick(request.externalId(), existing == null ? null : existing.externalId()),
                pick(request.datasourceType(), existing == null ? null : existing.datasourceType()),
                pick(request.openType(), existing == null ? null : existing.openType()),
                pick(request.board(), existing == null ? null : existing.board()),
                pick(request.ouponSpecies(), existing == null ? null : existing.ouponSpecies()),
                pick(request.stoctInvestNature(), existing == null ? null : existing.stoctInvestNature()),
                pick(request.chengTouElvel(), existing == null ? null : existing.chengTouElvel()),
                pick(request.chengTouFalg(), existing == null ? null : existing.chengTouFalg()),
                request.colRate() != null ? request.colRate()
                        : existing == null ? BigDecimal.ZERO : existing.colRate(),
                request.repoInitialDate() != null ? request.repoInitialDate()
                        : existing == null ? AssetRepository.DEFAULT_REPO_DATE : existing.repoInitialDate(),
                request.repoDueDate() != null ? request.repoDueDate()
                        : existing == null ? AssetRepository.DEFAULT_REPO_DATE : existing.repoDueDate(),
                pick(request.isModify(), existing == null ? null : existing.isModify()),
                existing == null ? operator : existing.createUser(),
                existing == null ? now : existing.createTime(),
                operator,
                now);
    }

    private static String pick(String requested, String existing) {
        return requested != null ? requested : existing;
    }

    private static AssetView toView(AssetRepository.AssetRow row) {
        return new AssetView(
                row.secId(), row.secName(), row.secAbbr(), row.secType(), row.secType2(), row.secType3(),
                row.ccy(), row.customerName(), row.tradeMarket(), row.riskRating(), row.startDate(),
                row.endDate(), row.vdate(), row.mdate(), row.marketId(), row.externalId(),
                row.datasourceType(), row.openType(), row.board(), row.ouponSpecies(),
                row.stoctInvestNature(), row.chengTouElvel(), row.chengTouFalg(), row.colRate(),
                row.repoInitialDate(), row.repoDueDate(), row.isModify(), row.createUser(),
                row.createTime(), row.updateUser(), row.updateTime());
    }

    public record AssetRequest(String secId,
                               String secName,
                               String secAbbr,
                               String secType,
                               String secType2,
                               String secType3,
                               String ccy,
                               String customerName,
                               String tradeMarket,
                               String riskRating,
                               LocalDate startDate,
                               LocalDate endDate,
                               LocalDate vdate,
                               LocalDate mdate,
                               String marketId,
                               String externalId,
                               String datasourceType,
                               String openType,
                               String board,
                               String ouponSpecies,
                               String stoctInvestNature,
                               String chengTouElvel,
                               String chengTouFalg,
                               BigDecimal colRate,
                               LocalDate repoInitialDate,
                               LocalDate repoDueDate,
                               String isModify) {
    }

    public record RedemptionRequest(String seqNo,
                                    String openType,
                                    LocalDate raiseStartDate,
                                    LocalDate raiseEndDate,
                                    LocalDate vdate,
                                    LocalDate tropFundNextOpenDate,
                                    String inputType) {
    }

    public record AssetView(String secId,
                            String secName,
                            String secAbbr,
                            String secType,
                            String secType2,
                            String secType3,
                            String ccy,
                            String customerName,
                            String tradeMarket,
                            String riskRating,
                            LocalDate startDate,
                            LocalDate endDate,
                            LocalDate vdate,
                            LocalDate mdate,
                            String marketId,
                            String externalId,
                            String datasourceType,
                            String openType,
                            String board,
                            String ouponSpecies,
                            String stoctInvestNature,
                            String chengTouElvel,
                            String chengTouFalg,
                            BigDecimal colRate,
                            LocalDate repoInitialDate,
                            LocalDate repoDueDate,
                            String isModify,
                            String createUser,
                            LocalDateTime createTime,
                            String updateUser,
                            LocalDateTime updateTime) {
    }
}
