package com.sep.notificationservice.webhook;

import java.math.RoundingMode;
import java.time.Instant;
import java.util.UUID;

/**
 * Body of the status webhook sent to the merchant (payment-contracts.md, section 4.2).
 * The amount is a string with 2 decimals, so the merchant can compare it exactly.
 */
public record WebhookBody(
    String eventId,
    UUID transactionId,
    String merchantId,
    String merchantOrderId,
    String status,
    String amount,
    String currency,
    String paymentMethod,
    String globalTransactionId,
    Instant occurredAt
) {

    static WebhookBody from(String eventId, StatusEvent event) {
        return new WebhookBody(eventId, event.transactionId(), event.merchantId(), event.merchantOrderId(),
            event.status(), event.amount().setScale(2, RoundingMode.HALF_UP).toPlainString(), event.currency(),
            event.paymentMethod(), event.globalTransactionId(), event.timestamp());
    }
}
