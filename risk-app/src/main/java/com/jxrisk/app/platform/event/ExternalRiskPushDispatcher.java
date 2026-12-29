package com.jxrisk.app.platform.event;

import com.jxrisk.ext.api.DomainEvent;
import com.jxrisk.ext.api.ExternalRiskPushExt;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.Comparator;
import java.util.List;
import java.util.Set;

/**
 * Dispatches committed risk domain events to registered {@link ExternalRiskPushExt}
 * extensions (for example customer-provided {@code zgrisk} jars under {@code ./ext/}).
 * Extensions are isolated from business code and are invoked only after commit.
 */
@Component
public class ExternalRiskPushDispatcher {

    private static final Logger log = LoggerFactory.getLogger(ExternalRiskPushDispatcher.class);
    private static final Set<String> PUSH_EVENT_TYPES = Set.of(
            DomainEvent.EVENT_FIVELEVEL_CHANGED,
            DomainEvent.EVENT_THREELIST_CHANGED);

    private final List<ExternalRiskPushExt> extensions;

    public ExternalRiskPushDispatcher(List<ExternalRiskPushExt> extensions) {
        this.extensions = extensions == null ? List.of() : List.copyOf(extensions);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onDomainEvent(DomainEvent event) {
        if (event == null || !PUSH_EVENT_TYPES.contains(event.eventType())) {
            return;
        }
        extensions.stream()
                .filter(ext -> ext != null && ext.enabled() && ext.supports(event))
                .sorted(Comparator.comparingInt(ExternalRiskPushExt::order))
                .forEach(ext -> dispatch(ext, event));
    }

    private static void dispatch(ExternalRiskPushExt extension, DomainEvent event) {
        try {
            extension.onRiskEvent(event);
        } catch (RuntimeException ex) {
            log.warn("External risk push extension {} failed for event {}: {}",
                    extension.providerId(), event.eventType(), ex.getMessage());
        }
    }
}
