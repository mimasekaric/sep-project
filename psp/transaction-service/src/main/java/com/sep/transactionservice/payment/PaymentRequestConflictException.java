package com.sep.transactionservice.payment;

/**
 * The merchantOrderId already exists with a different amount or currency (spec case 1). Mapped to HTTP 409.
 */
public class PaymentRequestConflictException extends RuntimeException {

    public PaymentRequestConflictException() {
        super("Transaction with this merchantOrderId already exists with a different amount or currency");
    }
}
