package com.sep.cardplugin.payment;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.client.discovery.DiscoveryClient;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Forwards the bank's result to transaction-service, found through Eureka (any running instance).
 * The injected builder presents the card-plugin certificate and trusts only our CA.
 */
@Component
public class TransactionServiceClient {

    static final String SERVICE = "transaction-service";

    private final DiscoveryClient discoveryClient;
    private final RestClient restClient;

    public TransactionServiceClient(DiscoveryClient discoveryClient, RestClient.Builder restClientBuilder) {
        this.discoveryClient = discoveryClient;
        this.restClient = restClientBuilder.build();
    }

    /** @return the PSP status after the result (SUCCESS, FAILED, ...) */
    public String forwardBankResult(BankResult result) {
        List<ServiceInstance> instances = discoveryClient.getInstances(SERVICE);
        if (instances.isEmpty()) {
            throw new BankUnavailableException("transaction-service is not available", null);
        }
        ServiceInstance instance = instances.get(ThreadLocalRandom.current().nextInt(instances.size()));
        try {
            Map<String, String> answer = restClient.post()
                .uri(instance.getUri().resolve("/internal/payments/bank-result"))
                .body(result)
                .retrieve()
                .body(new ParameterizedTypeReference<Map<String, String>>() { });
            return answer == null ? null : answer.get("status");
        } catch (RestClientException e) {
            throw new BankUnavailableException("transaction-service did not accept the result", e);
        }
    }
}
