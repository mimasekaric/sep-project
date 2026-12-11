package com.sep.notificationservice.webhook;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Status event from transaction-service, as it is stored in its outbox (PaymentStatusEvent there).
 */
public record StatusEvent(
    String merchantId,
    String merchantOrderId,
    UUID transactionId,
    String status,
    BigDecimal amount,
    String currency,
    String paymentMethod,
    String globalTransactionId,
    Instant timestamp
) {
}
