package com.sep.cardplugin.payment;

import java.time.Instant;


public record BankPaymentResponse(String paymentId, String paymentUrl, Instant expiresAt) {
}
