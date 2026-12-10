package com.sep.transactionservice.merchant;

/**
 * Verifies a merchant's API key and returns its settings. Implemented by client-service (Student 1).
 */
public interface MerchantClient {

    /**
     * @throws InvalidMerchantCredentialsException if the merchant does not exist or the API key is wrong
     */
    MerchantInfo verify(String merchantId, String apiKey);
    /**
     * Merchant settings without the API key, for the checkout page (the buyer has no API key).
     * Internal call between services only, never exposed through psp-gateway.
     */
    MerchantInfo getMerchant(String merchantId);
}
