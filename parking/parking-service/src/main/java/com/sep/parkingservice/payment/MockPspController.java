package com.sep.parkingservice.payment;

import java.net.URI;
import java.time.Instant;
import java.util.UUID;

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
 * Its checkout page has three buttons that send the signed status webhook (section 4.2) and then redirect the
 * buyer back to the parking frontend (section 4.3), like the real PSP will.
 */
@Slf4j
@RestController
@RequestMapping("/mock-psp")
@Profile("mock-psp")
public class MockPspController {

    private final RestClient restClient;
    private final JsonMapper jsonMapper;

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
    @PostMapping("/api/payments")
    @ResponseStatus(HttpStatus.CREATED)
    public InitResponse init(@RequestHeader("X-API-Key") String key, @RequestBody InitRequest request) {
        if (!apiKey.equals(key)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid merchant credentials");
        }
        UUID transactionId = UUID.randomUUID();
        String paymentUrl = "https://localhost:8082/mock-psp/checkout?merchantOrderId=" + request.merchantOrderId()
                + "&amount=" + request.amount() + "&currency=" + request.currency();
        return new InitResponse(transactionId, paymentUrl, "CREATED", Instant.now().plusSeconds(15 * 60));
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
                + "<button name='status' value='ERROR'>Error</button>"
                + "</form>";
    }

    /** A button was clicked: send the signed webhook, then redirect the buyer to the parking result page. */
    @PostMapping("/checkout")
    public ResponseEntity<Void> finish(@RequestParam UUID merchantOrderId, @RequestParam String amount,
                                       @RequestParam String currency, @RequestParam String status) {
        String eventId = UUID.randomUUID().toString();
        PspWebhook webhook = new PspWebhook(eventId, UUID.randomUUID().toString(), "PARKING-001", merchantOrderId,
                status, amount, currency, "CARD", "SUCCESS".equals(status) ? "GTX-MOCK-" + eventId : null,
                Instant.now());
        String body = jsonMapper.writeValueAsString(webhook);
        String timestamp = String.valueOf(Instant.now().getEpochSecond());
        try {
            restClient.post()
                    .uri(webhookUrl)
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("X-PSP-Event-Id", eventId)
                    .header("X-PSP-Timestamp", timestamp)
                    .header("X-PSP-Signature", "sha256=" + WebhookController.hmacSha256(hmacSecret, timestamp + "." + body))
                    .body(body)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException e) {
            // the real PSP would retry later; the result page then still shows "pending"
            log.warn("Mock PSP could not deliver the webhook: {}", e.getMessage());
        }

        String page = switch (status) {
            case "SUCCESS" -> "success";
            case "FAILED" -> "failed";
            default -> "error";
        };
        URI redirect = URI.create(frontendUrl + "/payment/" + page + "?merchantOrderId=" + merchantOrderId);
        return ResponseEntity.status(HttpStatus.FOUND).location(redirect).build();
    }
}
