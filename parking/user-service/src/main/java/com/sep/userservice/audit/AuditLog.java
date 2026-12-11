package com.sep.userservice.audit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Security audit log (PCI DSS 10): logins, failed logins, registrations. Written through the logger named
 * AUDIT; the key-value pairs become ECS fields in the JSON log. Never pass passwords or tokens here.
 */
@Component
public class AuditLog {

    private static final Logger AUDIT = LoggerFactory.getLogger("AUDIT");

    public void success(String action, Long userId) {
        AUDIT.atInfo()
                .addKeyValue("event.action", action)
                .addKeyValue("event.outcome", "success")
                .addKeyValue("user.id", userId)
                .log(action + " success");
    }

    public void failure(String action, Long userId, String reason) {
        AUDIT.atWarn()
                .addKeyValue("event.action", action)
                .addKeyValue("event.outcome", "failure")
                .addKeyValue("event.reason", reason)
                .addKeyValue("user.id", userId)
                .log(action + " failure");
    }
}
