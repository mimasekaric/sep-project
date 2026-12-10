package com.sep.transactionservice.plugin;

/**
 * Answer of a payment plug-in: the bank's PAYMENT_ID and the page the buyer is redirected to.
 */
public record PluginPaymentResponse(String paymentId, String paymentUrl) {
}
