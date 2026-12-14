package com.sep.bankservice.payment;

import java.time.Instant;
import java.util.UUID;


public record PspPaymentResponse(UUID paymentId, String paymentUrl, Instant expiresAt) {
}
