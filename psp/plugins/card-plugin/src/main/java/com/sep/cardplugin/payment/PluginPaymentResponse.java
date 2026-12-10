package com.sep.cardplugin.payment;

/**
 * Answer to transaction-service: the bank's PAYMENT_ID and PAYMENT_URL.
 */
public record PluginPaymentResponse(String paymentId, String paymentUrl) {
}
