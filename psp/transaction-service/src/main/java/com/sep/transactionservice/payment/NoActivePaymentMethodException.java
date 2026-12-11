package com.sep.transactionservice.payment;

/**
 * The merchant has no active payment method, so the buyer could not pay. Mapped to HTTP 400.
 */
public class NoActivePaymentMethodException extends RuntimeException {

    public NoActivePaymentMethodException() {
        super("Merchant has no active payment method");
    }
}
