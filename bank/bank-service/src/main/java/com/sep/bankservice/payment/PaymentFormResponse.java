package com.sep.bankservice.payment;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * What the payment form shows. Never contains card data. The amount is only shown, never edited (spec 4e).
 */
public record PaymentFormResponse(
    UUID paymentId,
    String merchantName,
    BigDecimal amount,
    String currency,
    PaymentStatus status,
    Instant expiresAt
) {
}
