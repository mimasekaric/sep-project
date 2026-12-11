package com.sep.parkingservice.payment;

import java.time.Instant;
import java.util.UUID;

/** Body of the PSP status webhook (payment-contracts.md, section 4.2). */
public record PspWebhook(String eventId, String transactionId, String merchantId, UUID merchantOrderId,
                         String status, String amount, String currency, String paymentMethod,
                         String globalTransactionId, Instant occurredAt) {
}
