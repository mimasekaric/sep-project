package com.sep.transactionservice.plugin;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.client.discovery.DiscoveryClient;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Finds the plug-in of a payment method in Eureka (metadata "payment-method") and calls it.
 * Every plug-in has the same endpoint, so a new payment method needs no change here (spec: pluggable PSP).
 */
@Component
public class PluginClient {

    private static final Logger log = LoggerFactory.getLogger(PluginClient.class);

    /** Metadata key set in each plug-in's application.yml (eureka.instance.metadata-map). */
    static final String METADATA_KEY = "payment-method";
    static final String START_PAYMENT_PATH = "/api/plugin/payments";

    private final DiscoveryClient discoveryClient;
    private final RestClient restClient;

    /** The injected builder trusts only our CA (spring.http.clients.ssl.bundle: sep). */
    public PluginClient(DiscoveryClient discoveryClient, RestClient.Builder restClientBuilder) {
        this.discoveryClient = discoveryClient;
        this.restClient = restClientBuilder.build();
    }

    public PluginPaymentResponse startPayment(String method, PluginPaymentRequest request) {
        ServiceInstance plugin = findPlugin(method);
        try {
            return restClient.post()
                .uri(plugin.getUri().resolve(START_PAYMENT_PATH))
                .body(request)
                .retrieve()
                .body(PluginPaymentResponse.class);
        } catch (RestClientException e) {
            log.warn("Plug-in {} at {} failed for transaction {}: {}",
                method, plugin.getUri(), request.transactionId(), e.getMessage());
            throw new PluginUnavailableException(method, e);
        }
    }

    /** A running instance whose metadata says it handles this method; a random one if there are several. */
    private ServiceInstance findPlugin(String method) {
        List<ServiceInstance> candidates = discoveryClient.getServices().stream()
            .flatMap(service -> discoveryClient.getInstances(service).stream())
            .filter(instance -> method.equals(instance.getMetadata().get(METADATA_KEY)))
            .toList();
        if (candidates.isEmpty()) {
            throw new PluginUnavailableException(method, null);
        }
        return candidates.get(ThreadLocalRandom.current().nextInt(candidates.size()));
    }
}
