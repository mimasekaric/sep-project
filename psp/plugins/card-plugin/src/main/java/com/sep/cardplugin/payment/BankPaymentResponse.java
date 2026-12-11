package com.sep.cardplugin.payment;

import java.time.Instant;

/**
 * Answer of the bank (format E): one payment form per PAYMENT_ID, valid until expiresAt.
 */
public record BankPaymentResponse(String paymentId, String paymentUrl, Instant expiresAt) {
}
