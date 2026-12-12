package com.sep.qrplugin.payment;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Calls the acquirer bank over mTLS: the injected builder uses SSL bundle "sep", whose keystore holds
 * the qr-plugin certificate, so the bank can authenticate the PSP (spec step 3a).
 */
@Component
public class BankClient {

    private static final Logger log = LoggerFactory.getLogger(BankClient.class);

    private final RestClient restClient;

    public BankClient(RestClient.Builder restClientBuilder, @Value("${bank.url}") String bankUrl) {
        this.restClient = restClientBuilder.baseUrl(bankUrl).build();
    }

    /**
     * If the bank does not answer, the SAME request is sent once more: the bank keeps UNIQUE (merchant_id, stan),
     * so a repeated request returns the same payment instead of creating a second one (spec Table 2).
     */
    public BankPaymentResponse createPayment(BankPaymentRequest request) {
        try {
            return send(request);
        } catch (ResourceAccessException firstTimeout) {
            log.warn("Bank did not answer for STAN {}, retrying once", request.stan());
            try {
                return send(request);
            } catch (RestClientException e) {
                throw new BankUnavailableException("Bank is not available", e);
            }
        } catch (RestClientException e) {
            log.warn("Bank rejected the request for STAN {}: {}", request.stan(), e.getMessage());
            throw new BankUnavailableException("Bank rejected the request", e);
        }
    }

    private BankPaymentResponse send(BankPaymentRequest request) {
        return restClient.post()
            .uri("/api/psp/payments")
            .body(request)
            .retrieve()
            .body(BankPaymentResponse.class);
    }

    /**
     * Status of a payment (payment-contracts.md, section 3.3; sequence 2, steps 12-13).
     * Returns null if the bank does not know the payment (404).
     */
    public BankResult status(String bankMerchantId, Long stan) {
        try {
            return restClient.get()
                .uri("/api/psp/payments?merchantId={merchantId}&stan={stan}", bankMerchantId, stan)
                .retrieve()
                .body(BankResult.class);
        } catch (HttpClientErrorException.NotFound e) {
            return null;
        }
    }
}
