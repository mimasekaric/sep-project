package com.sep.transactionservice.merchant;

/**
 * Unknown merchant or wrong API key. Mapped to HTTP 401. The message never contains the API key.
 */
public class InvalidMerchantCredentialsException extends RuntimeException {

    public InvalidMerchantCredentialsException() {
        super("Invalid merchant credentials");
    }
}
