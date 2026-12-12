package com.sep.transactionservice.merchant;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.client.discovery.DiscoveryClient;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Merchant data from client-service (internal API, docs/api/client-service.md).
 * mTLS: the injected builder uses SSL bundle "sep", so client-service sees the transaction-service certificate.
 * client-service is found in Eureka, the same way as the plug-ins (PluginClient).
 */
@Component
public class ClientServiceMerchantClient implements MerchantClient {

    private static final Logger log = LoggerFactory.getLogger(ClientServiceMerchantClient.class);

    static final String SERVICE_ID = "client-service";

    // Bodies of the client-service internal API. Fields we do not need (webhookUrl, hmacSecret) are not read.
    record AuthenticateRequest(String merchantId, String apiKey) {
    }

    record AuthenticatedMerchant(Long clientId, String clientName, String merchantId, String merchantName,
                                 List<String> paymentMethods, String successUrl, String failedUrl,
                                 String errorUrl) {
    }

    record MethodConfig(String code, Map<String, String> config) {
    }

    record MerchantDetails(Long clientId, String clientName, String merchantId, String merchantName,
                           String successUrl, String failedUrl, String errorUrl,
                           List<MethodConfig> paymentMethods) {
    }

    private final DiscoveryClient discoveryClient;
    private final RestClient restClient;

    public ClientServiceMerchantClient(DiscoveryClient discoveryClient, RestClient.Builder restClientBuilder) {
        this.discoveryClient = discoveryClient;
        this.restClient = restClientBuilder.build();
    }

    /** POST /internal/merchants/authenticate: 401 for an unknown merchant or a wrong API key. */
    @Override
    public MerchantInfo verify(String merchantId, String apiKey) {
        if (merchantId == null || apiKey == null || apiKey.isBlank()) {
            throw new InvalidMerchantCredentialsException();
        }
        try {
            AuthenticatedMerchant m = restClient.post()
                .uri(clientService().getUri().resolve("/internal/merchants/authenticate"))
                .body(new AuthenticateRequest(merchantId, apiKey))
                .retrieve()
                .body(AuthenticatedMerchant.class);
            // init needs only the codes; the settings (config) are read later, at checkout
            List<PaymentMethodInfo> methods = m.paymentMethods().stream()
                .map(code -> new PaymentMethodInfo(code, Map.of()))
                .toList();
            return new MerchantInfo(m.merchantId(), m.merchantName(), m.clientId(), methods,
                m.successUrl(), m.failedUrl(), m.errorUrl());
        } catch (HttpClientErrorException.Unauthorized e) {
            throw new InvalidMerchantCredentialsException();
        } catch (RestClientException e) {
            log.warn("client-service did not authenticate merchant {}: {}", merchantId, e.getMessage());
            throw new MerchantServiceUnavailableException(e);
        }
    }

    /** GET /internal/merchants/{merchantId}: active methods with their settings, e.g. CARD {bankMerchantId}. */
    @Override
    public MerchantInfo getMerchant(String merchantId) {
        try {
            MerchantDetails d = restClient.get()
                .uri(clientService().getUri().resolve("/internal/merchants/" + merchantId))
                .retrieve()
                .body(MerchantDetails.class);
            List<PaymentMethodInfo> methods = d.paymentMethods().stream()
                .map(m -> new PaymentMethodInfo(m.code(), m.config()))
                .toList();
            return new MerchantInfo(d.merchantId(), d.merchantName(), d.clientId(), methods,
                d.successUrl(), d.failedUrl(), d.errorUrl());
        } catch (RestClientException e) {
            log.warn("client-service did not return merchant {}: {}", merchantId, e.getMessage());
            throw new MerchantServiceUnavailableException(e);
        }
    }

    /** A running client-service instance from Eureka; a random one if there are several. */
    private ServiceInstance clientService() {
        List<ServiceInstance> instances = discoveryClient.getInstances(SERVICE_ID);
        if (instances.isEmpty()) {
            throw new MerchantServiceUnavailableException(null);
        }
        return instances.get(ThreadLocalRandom.current().nextInt(instances.size()));
    }
}
