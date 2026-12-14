package com.sep.transactionservice.payment;


public class PaymentRequestConflictException extends RuntimeException {

    public PaymentRequestConflictException() {
        super("Transaction with this merchantOrderId already exists with a different amount or currency");
    }
}
