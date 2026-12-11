package com.sep.bankservice.payment;

import java.time.Instant;
import java.util.UUID;

/**
 * PAYMENT_ID and PAYMENT_URL (spec step 3): the page where the buyer enters the card, valid until expiresAt.
 */
public record PspPaymentResponse(UUID paymentId, String paymentUrl, Instant expiresAt) {
}
