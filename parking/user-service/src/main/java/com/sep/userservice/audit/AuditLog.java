package com.sep.userservice.audit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.spi.LoggingEventBuilder;
import org.springframework.stereotype.Component;

/**
 * Security audit trail (PCI DSS 10.2): one log line per security-relevant event, written through the
 * logger named {@code AUDIT} with ECS fields. Never pass passwords, tokens or other secrets here.
 */
@Component
public class AuditLog {

    private static final Logger AUDIT = LoggerFactory.getLogger("AUDIT");

    public void success(String action, Long userId, String sourceIp) {
        event(AUDIT.atInfo(), action, "success", userId, sourceIp, null);
    }

    public void failure(String action, Long userId, String sourceIp, String reason) {
        event(AUDIT.atWarn(), action, "failure", userId, sourceIp, reason);
    }

    private static void event(LoggingEventBuilder builder, String action, String outcome, Long userId,
                              String sourceIp, String reason) {
        builder = builder.addKeyValue("event.category", "authentication")
                .addKeyValue("event.action", action)
                .addKeyValue("event.outcome", outcome);
        if (userId != null) {
            builder = builder.addKeyValue("user.id", userId);
        }
        if (sourceIp != null) {
            builder = builder.addKeyValue("source.ip", sourceIp);
        }
        if (reason != null) {
            builder = builder.addKeyValue("event.reason", reason);
        }
        builder.log("{} {}", action, outcome);
    }
}
