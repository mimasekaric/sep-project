package com.sep.transactionservice.payment;

import java.time.Instant;
import java.util.UUID;

/**
 * Answer of the status check (payment-contracts.md, section 5): the webhook body without eventId.
 * The amount is a string with 2 decimals, as in the webhook.
 */
public record PaymentStatusResponse(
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
}
