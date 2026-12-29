package com.jxrisk.app.platform.event;

import com.jxrisk.ext.api.DomainEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/**
 * Publishes domain events through Spring's {@link ApplicationEventPublisher}.
 *
 * <p>When a transaction is active, {@link CacheInvalidationEventListener} uses
 * {@code @TransactionalEventListener(phase = AFTER_COMMIT)} so listeners only run after a
 * successful commit; rolled-back transactions never trigger cache invalidation. Without an
 * active transaction the transactional listener falls back to synchronous execution.</p>
 */
@Component
public class DomainEventPublisher {

    private final ApplicationEventPublisher applicationEventPublisher;

    public DomainEventPublisher(ApplicationEventPublisher applicationEventPublisher) {
        if (applicationEventPublisher == null) {
            throw new IllegalArgumentException("applicationEventPublisher must not be null");
        }
        this.applicationEventPublisher = applicationEventPublisher;
    }

    /**
     * Publishes the event for delivery after the current transaction commits (or immediately
     * and synchronously when no transaction is active).
     */
    public void publishAfterCommit(DomainEvent event) {
        if (event == null) {
            throw new IllegalArgumentException("event must not be null");
        }
        applicationEventPublisher.publishEvent(event);
    }
}
