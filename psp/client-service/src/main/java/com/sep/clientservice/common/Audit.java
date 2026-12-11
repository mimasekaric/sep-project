package com.sep.clientservice.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.spi.LoggingEventBuilder;

/**
 * Audit trail (PCI DSS 10.2): security relevant events go to the logger named {@code AUDIT} with ECS fields
 * ({@code event.action}, {@code event.outcome}, {@code user.name}, ...), so they can be filtered in Kibana.
 * <p>
 * Never pass passwords, API keys, secrets or tokens here.
 */
public final class Audit {

    private static final Logger LOG = LoggerFactory.getLogger("AUDIT");

    private Audit() {
    }

    /** @param details key/value pairs, e.g. {@code "client.id", 5, "merchant.id", "MER-..."} */
    public static void success(String action, String user, Object... details) {
        event(action, "success", user, details).log("{} succeeded", action);
    }

    public static void failure(String action, String user, String reason, Object... details) {
        event(action, "failure", user, details).addKeyValue("event.reason", reason).log("{} failed: {}", action, reason);
    }

    private static LoggingEventBuilder event(String action, String outcome, String user, Object... details) {
        LoggingEventBuilder event = (outcome.equals("success") ? LOG.atInfo() : LOG.atWarn())
                .addKeyValue("event.action", action)
                .addKeyValue("event.outcome", outcome)
                .addKeyValue("user.name", user == null ? "anonymous" : user);
        for (int i = 0; i + 1 < details.length; i += 2) {
            event = event.addKeyValue(String.valueOf(details[i]), details[i + 1]);
        }
        return event;
    }
}
