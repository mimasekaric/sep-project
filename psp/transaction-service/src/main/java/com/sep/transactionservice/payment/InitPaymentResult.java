package com.sep.transactionservice.payment;

/**
 * Result of an initialization: created = false when the same merchantOrderId was already initialized.
 */
public record InitPaymentResult(InitPaymentResponse response, boolean created) {
}
