package com.sep.transactionservice.result;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Status message for the merchant (format G), stored in outbox_event and sent as a webhook (step 7.6).
 */
public record PaymentStatusEvent(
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
