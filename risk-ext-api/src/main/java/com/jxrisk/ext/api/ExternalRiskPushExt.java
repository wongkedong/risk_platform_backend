package com.jxrisk.ext.api;

/**
 * Extension point for outbound risk pushes (for example {@code zgrisk}). Customer-specific
 * implementations are packaged as external extension JARs under {@code ./ext/} and are
 * discovered by the platform; when an event such as {@code EVENT_FIVELEVEL_CHANGED} commits,
 * the platform dispatches it to every enabled implementation.
 */
public interface ExternalRiskPushExt {

    String providerId();

    default int order() {
        return 100;
    }

    default boolean enabled() {
        return true;
    }

    /**
     * Returns whether this extension wants to receive the given domain event.
     */
    default boolean supports(DomainEvent event) {
        return event != null;
    }

    /**
     * Called after the originating transaction commits.
     */
    void onRiskEvent(DomainEvent event);
}
