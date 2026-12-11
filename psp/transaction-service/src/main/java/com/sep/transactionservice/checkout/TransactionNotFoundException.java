package com.sep.transactionservice.checkout;

/**
 * No transaction with this public id. Mapped to HTTP 404.
 */
public class TransactionNotFoundException extends RuntimeException {

    public TransactionNotFoundException() {
        super("Transaction not found");
    }
}
