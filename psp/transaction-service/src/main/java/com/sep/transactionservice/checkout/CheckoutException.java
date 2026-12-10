package com.sep.transactionservice.checkout;

import org.springframework.http.HttpStatus;

/**
 * A checkout request that cannot be done in the current state of the transaction.
 */
public class CheckoutException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    private CheckoutException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public static CheckoutException expired() {
        return new CheckoutException(HttpStatus.GONE, "TRANSACTION_EXPIRED", "Transaction has expired");
    }

    public static CheckoutException notPayable() {
        return new CheckoutException(HttpStatus.CONFLICT, "TRANSACTION_NOT_PAYABLE",
            "Transaction is already finished");
    }

    public static CheckoutException methodNotAvailable() {
        return new CheckoutException(HttpStatus.BAD_REQUEST, "PAYMENT_METHOD_NOT_AVAILABLE",
            "The merchant does not accept this payment method");
    }

    public static CheckoutException methodAlreadyChosen() {
        return new CheckoutException(HttpStatus.CONFLICT, "METHOD_ALREADY_CHOSEN",
            "Another payment method was already chosen for this transaction");
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }
}
