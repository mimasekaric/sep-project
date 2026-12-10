package com.sep.transactionservice.plugin;

/**
 * No running plug-in for the payment method, or it did not answer. Mapped to HTTP 502.
 */
public class PluginUnavailableException extends RuntimeException {

    public PluginUnavailableException(String method, Throwable cause) {
        super("Payment method " + method + " is not available at the moment", cause);
    }
}
