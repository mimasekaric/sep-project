package com.sep.notificationservice.webhook;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.client.discovery.DiscoveryClient;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Reads the merchant's webhook URL and HMAC secret from client-service (GET /internal/merchants/{merchantId}).
 * client-service is found through Eureka; the injected builder presents the notification-service certificate
 * (mTLS - client-service accepts /internal/** only from PSP services) and trusts only our CA.
 */
@Component
public class ClientServiceClient {

    static final String SERVICE = "client-service";

    /** Only the fields needed here; client-service sends more. hmacSecret is never logged. */
    public record WebhookSettings(String webhookUrl, String hmacSecret) {
    }

    private final DiscoveryClient discoveryClient;
    private final RestClient restClient;

    public ClientServiceClient(DiscoveryClient discoveryClient, RestClient.Builder restClientBuilder) {
        this.discoveryClient = discoveryClient;
        this.restClient = restClientBuilder.build();
    }

    public WebhookSettings webhookSettings(String merchantId) {
        List<ServiceInstance> instances = discoveryClient.getInstances(SERVICE);
        if (instances.isEmpty()) {
            throw new IllegalStateException("client-service is not available");
        }
        ServiceInstance instance = instances.get(ThreadLocalRandom.current().nextInt(instances.size()));
        return restClient.get()
            .uri(instance.getUri() + "/internal/merchants/{merchantId}", merchantId)
            .retrieve()
            .body(WebhookSettings.class);
    }
}
