package com.sep.transactionservice.payment;


public class NoActivePaymentMethodException extends RuntimeException {

    public NoActivePaymentMethodException() {
        super("Merchant has no active payment method");
    }
}
