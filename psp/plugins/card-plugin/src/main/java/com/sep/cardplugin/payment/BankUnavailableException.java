package com.sep.cardplugin.payment;

/**
 * The bank did not answer or rejected the request. Mapped to HTTP 502 (transaction-service then shows
 * "payment method not available" and the buyer can try again with the same STAN).
 */
public class BankUnavailableException extends RuntimeException {

    public BankUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
