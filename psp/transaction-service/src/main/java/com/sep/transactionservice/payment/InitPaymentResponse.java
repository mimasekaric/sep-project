package com.sep.transactionservice.payment;

import java.time.Instant;
import java.util.UUID;

import com.sep.transactionservice.transaction.TransactionStatus;


public record InitPaymentResponse(
    UUID transactionId,
    String paymentUrl,
    TransactionStatus status,
    Instant expiresAt
) {
}
