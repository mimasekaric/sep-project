package com.sep.transactionservice.checkout;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.sep.transactionservice.transaction.TransactionStatus;


public record CheckoutResponse(
    UUID transactionId,
    String merchantName,
    BigDecimal amount,
    String currency,
    TransactionStatus status,
    Instant expiresAt,
    List<String> paymentMethods
) {
}
