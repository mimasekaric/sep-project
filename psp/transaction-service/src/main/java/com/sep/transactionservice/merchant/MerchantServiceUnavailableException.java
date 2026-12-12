package com.sep.transactionservice.merchant;

/** client-service is not running or did not answer: the PSP cannot check the merchant right now (502). */
public class MerchantServiceUnavailableException extends RuntimeException {

    public MerchantServiceUnavailableException(Throwable cause) {
        super("Merchant data is temporarily unavailable", cause);
    }
}
