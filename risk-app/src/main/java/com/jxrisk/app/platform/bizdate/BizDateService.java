package com.jxrisk.app.platform.bizdate;

import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.app.platform.auth.CurrentUserContext;
import com.jxrisk.app.platform.cache.CacheInvalidationService;
import com.jxrisk.ext.api.DomainEvent;
import com.jxrisk.ext.api.ErrorCode;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Twin-table platform business date service. Advancing the date updates {@code sys_date}
 * and {@code jxu_sys_date} in a single transaction and, only after commit, increments the
 * global cache epoch (L3) and publishes the {@code PLATFORM/DATE_ADVANCED} event.
 */
@Service
public class BizDateService {

    public static final String EVENT_PLATFORM_DATE_ADVANCED = "PLATFORM/DATE_ADVANCED";
    public static final String EPOCH_REASON = "PLATFORM_DATE_ADVANCED";

    private final BizDateRepository repository;
    private final CacheInvalidationService cacheInvalidationService;
    private final ApplicationEventPublisher eventPublisher;

    public BizDateService(BizDateRepository repository,
                          CacheInvalidationService cacheInvalidationService,
                          ApplicationEventPublisher eventPublisher) {
        this.repository = repository;
        this.cacheInvalidationService = cacheInvalidationService;
        this.eventPublisher = eventPublisher;
    }

    public BizDateView getBizDate() {
        LocalDate sysDate = repository.findSysDate().orElse(null);
        LocalDate jxuDate = repository.findJxuSysDate().orElse(null);
        LocalDate current = sysDate != null ? sysDate : jxuDate;
        return new BizDateView(
                current == null ? null : current.toString(),
                sysDate == null ? null : sysDate.toString(),
                jxuDate == null ? null : jxuDate.toString());
    }

    @Transactional
    public BizDateView advanceBizDate(LocalDate targetDate) {
        if (targetDate == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "目标平台日不能为空");
        }
        String operator = CurrentUserContext.current()
                .map(CurrentUserContext.CurrentUser::userId)
                .filter(id -> id != null && !id.isBlank())
                .orElse("system");
        repository.updateSysDate(targetDate, operator);
        repository.updateJxuSysDate(targetDate);

        Runnable afterCommit = () -> {
            cacheInvalidationService.incrementGlobalEpoch(EPOCH_REASON);
            publishDomainEvent(targetDate, operator);
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    afterCommit.run();
                }
            });
        } else {
            afterCommit.run();
        }
        return getBizDate();
    }

    private void publishDomainEvent(LocalDate targetDate, String operator) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("targetDate", targetDate.toString());
        payload.put("operator", operator);
        DomainEvent event = new DomainEvent(
                UUID.randomUUID().toString().replace("-", ""),
                EVENT_PLATFORM_DATE_ADVANCED,
                "PLATFORM",
                DomainEvent.STATE_SUCCEEDED,
                "default",
                targetDate.toString(),
                List.of("sys_date", "jxu_sys_date"),
                List.of(),
                List.of(EPOCH_REASON),
                Instant.now(),
                payload);
        eventPublisher.publishEvent(event);
    }

    public record BizDateView(String bizDate, String sysDate, String jxuSysDate) {
    }
}
