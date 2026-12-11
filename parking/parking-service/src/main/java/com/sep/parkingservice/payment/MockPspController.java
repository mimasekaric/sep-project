package com.sep.parkingservice.payment;

import java.time.Instant;
import java.util.UUID;

import com.sep.parkingservice.payment.PspClient.InitRequest;
import com.sep.parkingservice.payment.PspClient.InitResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.HtmlUtils;

/**
 * Fake PSP, used until the real transaction-service has POST /api/payments (payment-contracts.md, section 6).
 * Runs only with the Spring profile "mock-psp"; in that case psp.url points here.
 */
@RestController
@RequestMapping("/mock-psp")
@Profile("mock-psp")
public class MockPspController {

    @Value("${psp.api-key}")
    private String apiKey;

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

    /** Fake checkout page where the buyer is sent. Step 5 adds the buttons that send the webhook. */
    @GetMapping(value = "/checkout", produces = MediaType.TEXT_HTML_VALUE)
    public String checkout(@RequestParam String merchantOrderId, @RequestParam String amount,
                           @RequestParam String currency) {
        return "<h1>Mock PSP checkout</h1><p>Order " + HtmlUtils.htmlEscape(merchantOrderId) + "</p><p>Amount: "
                + HtmlUtils.htmlEscape(amount) + " " + HtmlUtils.htmlEscape(currency) + "</p>";
    }
}
