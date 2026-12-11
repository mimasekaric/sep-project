package com.sep.notificationservice.webhook;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;

class WebhookBodyTest {

    @Test
    void amountHasTwoDecimalsAndEventFieldsAreCopied() {
        UUID transactionId = UUID.randomUUID();
        Instant at = Instant.parse("2026-12-05T18:33:02Z");
        StatusEvent event = new StatusEvent("PARKING-001", "order-1", transactionId, "SUCCESS",
            new BigDecimal("250"), "RSD", "CARD", "GTX-1", at);

        WebhookBody body = WebhookBody.from("event-1", event);

        assertEquals("250.00", body.amount());
        assertEquals("event-1", body.eventId());
        assertEquals(transactionId, body.transactionId());
        assertEquals("order-1", body.merchantOrderId());
        assertEquals(at, body.occurredAt());
    }

    @Test
    void signatureIsHexHmacSha256() {
        // known value: HMAC-SHA256("key", "The quick brown fox jumps over the lazy dog")
        assertEquals("f7bc83f430538424b13298e6aa6fb143ef4d59a14946175997479dbc2d1a3cd8",
            WebhookSender.hmacSha256("key", "The quick brown fox jumps over the lazy dog"));
    }
}
