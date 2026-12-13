package com.sep.parkingservice.payment;

import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.sep.parkingservice.payment.PspClient.InitRequest;
import com.sep.parkingservice.payment.PspClient.InitResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.HtmlUtils;
import tools.jackson.databind.json.JsonMapper;

/**
 * Fake PSP, used until the real transaction-service has POST /api/payments (payment-contracts.md, section 6).
 * Runs only with the Spring profile "mock-psp"; in that case psp.url points here.
 * Its checkout page has buttons that send the signed status webhook (section 4.2) and then redirect the buyer back
 * to the parking frontend (section 4.3), like the real PSP will. It also answers the status check (section 5).
 */
@Slf4j
@RestController
@RequestMapping("/mock-psp")
@Profile("mock-psp")
public class MockPspController {

    /** A transaction without a final status expires after 15 minutes (special case 3). */
    private static final Duration EXPIRES_AFTER = Duration.ofMinutes(15);

    private final RestClient restClient;
    private final JsonMapper jsonMapper;

    /** The mock's "database": last known status of every transaction, by merchantOrderId (lost on restart). */
    private final Map<UUID, PspWebhook> transactions = new ConcurrentHashMap<>();

    @Value("${psp.api-key}")
    private String apiKey;
    @Value("${psp.hmac-secret}")
    private String hmacSecret;
    @Value("${mock-psp.webhook-url}")
    private String webhookUrl;
    @Value("${mock-psp.frontend-url}")
    private String frontendUrl;

    public MockPspController(RestClient.Builder builder, JsonMapper jsonMapper) {
        this.restClient = builder.build();
        this.jsonMapper = jsonMapper;
    }

    /** Same answer as the real PSP gives for a new transaction (section 1). */
    @PostMapping("/api/payments/init")
    @ResponseStatus(HttpStatus.CREATED)
    public InitResponse init(@RequestHeader("X-API-Key") String key, @RequestBody InitRequest request) {
        checkApiKey(key);
        UUID transactionId = UUID.randomUUID();
        transactions.put(request.merchantOrderId(), new PspWebhook(null, transactionId.toString(),
                request.merchantId(), request.merchantOrderId(), "CREATED", request.amount(), request.currency(),
                null, null, Instant.now()));
        String paymentUrl = "https://localhost:8082/mock-psp/checkout?merchantOrderId=" + request.merchantOrderId()
                + "&amount=" + request.amount() + "&currency=" + request.currency();
        return new InitResponse(transactionId, paymentUrl, "CREATED", Instant.now().plus(EXPIRES_AFTER));
    }

    /** Status check (section 5): the webhook body without eventId. */
    @GetMapping("/api/payments/status")
    public PspWebhook status(@RequestHeader("X-API-Key") String key, @RequestParam String merchantId,
                             @RequestParam UUID merchantOrderId) {
        checkApiKey(key);
        PspWebhook transaction = transactions.get(merchantOrderId);
        if (transaction == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Unknown order");
        }
        // the buyer never finished the payment
        if (transaction.status().equals("CREATED")
                && transaction.occurredAt().plus(EXPIRES_AFTER).isBefore(Instant.now())) {
            transaction = withStatus(transaction, "EXPIRED", null);
            transactions.put(merchantOrderId, transaction);
        }
        return transaction;
    }

    /** Fake checkout page where the buyer is sent. */
    @GetMapping(value = "/checkout", produces = MediaType.TEXT_HTML_VALUE)
    public String checkout(@RequestParam String merchantOrderId, @RequestParam String amount,
                           @RequestParam String currency) {
        String order = HtmlUtils.htmlEscape(merchantOrderId);
        String price = HtmlUtils.htmlEscape(amount) + " " + HtmlUtils.htmlEscape(currency);
        return "<h1>Mock PSP checkout</h1><p>Order " + order + "</p><p>Amount: " + price + "</p>"
                + "<form method='post' action='/mock-psp/checkout'>"
                + "<input type='hidden' name='merchantOrderId' value='" + order + "'>"
                + "<input type='hidden' name='amount' value='" + HtmlUtils.htmlEscape(amount) + "'>"
                + "<input type='hidden' name='currency' value='" + HtmlUtils.htmlEscape(currency) + "'>"
                + "<button name='status' value='SUCCESS'>Pay (success)</button> "
                + "<button name='status' value='FAILED'>Fail</button> "
                + "<button name='status' value='ERROR'>Error</button> "
                // special case 5: the payment succeeds but the webhook never arrives - the status check finds it
                + "<button name='status' value='SUCCESS_WEBHOOK_LOST'>Pay, but the webhook is lost</button>"
                + "</form>";
    }

    /** A button was clicked: send the signed webhook, then redirect the buyer to the parking result page. */
    @PostMapping("/checkout")
    public ResponseEntity<Void> finish(@RequestParam UUID merchantOrderId, @RequestParam String amount,
                                       @RequestParam String currency, @RequestParam String status) {
        boolean webhookLost = status.equals("SUCCESS_WEBHOOK_LOST");
        if (webhookLost) {
            status = "SUCCESS";
        }
        String eventId = UUID.randomUUID().toString();
        PspWebhook webhook = new PspWebhook(eventId, UUID.randomUUID().toString(), "PARKING-001", merchantOrderId,
                status, amount, currency, "CARD", "SUCCESS".equals(status) ? "GTX-MOCK-" + eventId : null,
                Instant.now());
        transactions.put(merchantOrderId, withStatus(webhook, status, webhook.globalTransactionId()));

        if (webhookLost) {
            log.info("Mock PSP: webhook for order {} is 'lost' on purpose", merchantOrderId);
        } else {
            sendWebhook(webhook);
        }

        String page = switch (status) {
            case "SUCCESS" -> "success";
            case "FAILED" -> "failed";
            default -> "error";
        };
        URI redirect = URI.create(frontendUrl + "/payment/" + page + "?merchantOrderId=" + merchantOrderId);
        return ResponseEntity.status(HttpStatus.FOUND).location(redirect).build();
    }

    private void sendWebhook(PspWebhook webhook) {
        String body = jsonMapper.writeValueAsString(webhook);
        String timestamp = String.valueOf(Instant.now().getEpochSecond());
        try {
            restClient.post()
                    .uri(webhookUrl)
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("X-PSP-Event-Id", webhook.eventId())
                    .header("X-PSP-Timestamp", timestamp)
                    .header("X-PSP-Signature", "sha256=" + WebhookController.hmacSha256(hmacSecret, timestamp + "." + body))
                    .body(body)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException e) {
            // the real PSP would retry later; the status check also finds the result
            log.warn("Mock PSP could not deliver the webhook: {}", e.getMessage());
        }
    }

    /** Copy of the transaction with a new status (records cannot be changed), without eventId. */
    private static PspWebhook withStatus(PspWebhook t, String status, String globalTransactionId) {
        return new PspWebhook(null, t.transactionId(), t.merchantId(), t.merchantOrderId(), status, t.amount(),
                t.currency(), t.paymentMethod(), globalTransactionId, t.occurredAt());
    }

    private void checkApiKey(String key) {
        if (!apiKey.equals(key)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid merchant credentials");
        }
    }
}
