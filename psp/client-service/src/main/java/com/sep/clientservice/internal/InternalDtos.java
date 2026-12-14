package com.sep.clientservice.internal;

import java.util.List;
import java.util.Map;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Request and response bodies of the internal API used by other PSP services. */
public final class InternalDtos {

    private InternalDtos() {
    }

    /** MERCHANT_ID and API key from a transaction init request (spec Table 1). */
    public record AuthenticateMerchantRequest(
            @NotBlank @Size(max = 50) String merchantId,
            @NotBlank @Size(max = 200) String apiKey) {
    }

    /**
     * A valid merchant. No secrets: this is what transaction-service needs to accept a payment.
     *
     * @param paymentMethods codes of the active payment methods with all required settings filled in
     *                       (shown on the checkout page)
     */
    public record AuthenticatedMerchant(
            Long clientId,
            String clientName,
            String merchantId,
            String merchantName,
            List<String> paymentMethods,
            String successUrl,
            String failedUrl,
            String errorUrl) {
    }

    /**
     * Everything the PSP needs to process a payment of a merchant and to notify the client.
     *
     * @param hmacSecret     signs the status webhook; only notification-service gets it, {@code null} for other callers
     * @param paymentMethods active methods with all required settings filled in, with the settings (plug-ins)
     */
    public record MerchantDetails(
            Long clientId,
            String clientName,
            String merchantId,
            String merchantName,
            String webhookUrl,
            String successUrl,
            String failedUrl,
            String errorUrl,
            String hmacSecret,
            List<MethodConfig> paymentMethods) {
    }

    /** @param config the method settings as {key: value} (e.g. {"bankMerchantId": "ACQ-100001"}), secrets decrypted */
    public record MethodConfig(String code, Map<String, String> config) {
    }
}
