package com.sep.bankservice.payment;

import org.springframework.http.HttpStatus;

/**
 * A request the bank refuses, with its HTTP status and code (format J).
 */
public class BankException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    private BankException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    /** MERCHANT_ID is not a merchant contracted with this bank (spec step 3a). */
    public static BankException unknownMerchant() {
        return new BankException(HttpStatus.NOT_FOUND, "UNKNOWN_MERCHANT", "Unknown merchant");
    }

    /** The same MERCHANT_ID + STAN was already used for a different amount, currency or method. */
    public static BankException stanConflict() {
        return new BankException(HttpStatus.CONFLICT, "STAN_CONFLICT",
            "STAN already used for a different payment");
    }

    public static BankException paymentNotFound() {
        return new BankException(HttpStatus.NOT_FOUND, "PAYMENT_NOT_FOUND", "Payment not found");
    }

    /** The form is valid only until expires_at (spec 4d). */
    public static BankException paymentExpired() {
        return new BankException(HttpStatus.GONE, "PAYMENT_EXPIRED", "Payment form has expired");
    }

    /** One form = one attempt (spec 4d). */
    public static BankException paymentAlreadyProcessed() {
        return new BankException(HttpStatus.CONFLICT, "PAYMENT_ALREADY_PROCESSED", "Payment was already processed");
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }
}
