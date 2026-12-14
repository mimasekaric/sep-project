package com.sep.parkingservice.payment;

import java.time.Instant;
import java.util.UUID;

import com.sep.parkingservice.order.ParkingOrder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

/**
 * Calls the PSP (docs/api/payment-contracts.md, section 1 = spec Table 1).
 * The API key goes in the X-API-Key header and is never logged.
 */
@Component
public class PspClient {

    private final RestClient restClient;
    private final String merchantId;
    private final String apiKey;

    public PspClient(RestClient.Builder builder, @Value("${psp.url}") String pspUrl,
                     @Value("${psp.merchant-id}") String merchantId, @Value("${psp.api-key}") String apiKey) {
        // the auto-configured builder trusts only our CA (ssl bundle "sep")
        this.restClient = builder.baseUrl(pspUrl).build();
        this.merchantId = merchantId;
        this.apiKey = apiKey;
    }

    /** Transaction init. Throws RestClientException if the PSP is down or rejects the request. */
    public InitResponse initPayment(ParkingOrder order) {
        InitRequest request = new InitRequest(merchantId, order.getAmount().setScale(2).toPlainString(),
                order.getCurrency(), order.getMerchantOrderId(), Instant.now());
        return restClient.post()
                .uri("/api/payments/init")
                .header("X-API-Key", apiKey)
                .body(request)
                .retrieve()
                .body(InitResponse.class);
    }

    /**
     * Status check (contracts section 5): the answer is the webhook body without eventId; the status can also be
     * CREATED or PENDING. Returns null if the PSP does not know the order (404).
     */
    public PspWebhook status(UUID merchantOrderId) {
        try {
            return restClient.get()
                    .uri("/api/payments/status?merchantId={merchantId}&merchantOrderId={merchantOrderId}",
                            merchantId, merchantOrderId)
                    .header("X-API-Key", apiKey)
                    .retrieve()
                    .body(PspWebhook.class);
        } catch (HttpClientErrorException.NotFound e) {
            return null;
        }
    }

    /** Amount is a string with 2 decimals, as the contract says. */
    public record InitRequest(String merchantId, String amount, String currency, UUID merchantOrderId,
                              Instant merchantTimestamp) {
    }

    public record InitResponse(UUID transactionId, String paymentUrl, String status, Instant expiresAt) {
    }
}
