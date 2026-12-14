package com.sep.notificationservice.webhook;

import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import tools.jackson.databind.json.JsonMapper;

/**
 * Sends each status event to the merchant as a signed webhook (payment-contracts.md, section 4.2).
 * <p>
 * If the merchant is down or answers with 5xx, the method throws and RabbitMQ delivers the message again
 * (spring.rabbitmq.listener.simple.retry in application.yml). A 4xx answer is not retried (it would only repeat).
 * After the last try the event is dropped; the merchant still gets the status with the status check (section 5).
 */
@Component
public class WebhookSender {

    private static final Logger log = LoggerFactory.getLogger(WebhookSender.class);

    private final ClientServiceClient clientService;
    private final RestClient restClient;
    private final JsonMapper jsonMapper;

    public WebhookSender(ClientServiceClient clientService, RestClient.Builder restClientBuilder,
                         JsonMapper jsonMapper) {
        this.clientService = clientService;
        this.restClient = restClientBuilder.build();
        this.jsonMapper = jsonMapper;
    }

    @RabbitListener(queues = NotificationConfig.QUEUE)
    public void onStatusEvent(Message message) {
        String eventId = message.getMessageProperties().getMessageId();
        try {
            send(eventId, jsonMapper.readValue(message.getBody(), StatusEvent.class));
        } catch (HttpClientErrorException e) {
            // 4xx: the merchant rejected the webhook (unknown order, bad request...) - sending it again gives the
            // same answer, so it is dropped; the merchant can still get the status with the status check
            log.warn("Webhook {} rejected by the merchant ({}), not retried", eventId, e.getStatusCode());
        } catch (RuntimeException e) {
            log.warn("Webhook {} not delivered, will retry: {}", eventId, e.getMessage());
            throw e; // RabbitMQ delivers the message again
        }
    }

    private void send(String eventId, StatusEvent event) {

        ClientServiceClient.WebhookSettings settings;
        try {
            settings = clientService.webhookSettings(event.merchantId());
        } catch (RestClientException e) {
            throw new IllegalStateException("client-service: " + e.getMessage(), e);
        }
        if (settings == null || settings.webhookUrl() == null || settings.webhookUrl().isBlank()) {
            log.warn("Merchant {} has no webhook URL, status {} of order {} not sent", event.merchantId(),
                event.status(), event.merchantOrderId());
            return;
        }

        // the signature is computed over exactly the bytes that are sent
        String body = jsonMapper.writeValueAsString(WebhookBody.from(eventId, event));
        String timestamp = String.valueOf(Instant.now().getEpochSecond());
        String signature = "sha256=" + hmacSha256(settings.hmacSecret(), timestamp + "." + body);

        restClient.post()
            .uri(settings.webhookUrl())
            .contentType(MediaType.APPLICATION_JSON)
            .header("X-PSP-Event-Id", eventId)
            .header("X-PSP-Timestamp", timestamp)
            .header("X-PSP-Signature", signature)
            .body(body)
            .retrieve()
            .toBodilessEntity(); // a non-2xx answer throws (RestClientException) -> RabbitMQ retries

        log.info("Webhook sent: merchant {}, order {}, status {}", event.merchantId(), event.merchantOrderId(),
            event.status());
    }

    static String hmacSha256(String secret, String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException | InvalidKeyException e) {
            throw new IllegalStateException("HMAC-SHA256 not available", e);
        }
    }
}
