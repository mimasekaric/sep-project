package com.sep.parkingservice.payment;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Receives the payment status from the PSP (payment-contracts.md, section 4.2). This URL is public (no user token),
 * so every request must carry a valid HMAC signature made with the secret only we and the PSP know.
 */
@Slf4j
@RestController
@RequiredArgsConstructor
public class WebhookController {

    /** Max age of a webhook (replay protection): 5 minutes. */
    private static final long MAX_AGE_SECONDS = 300;

    private final PaymentResultService paymentResultService;
    private final JsonMapper jsonMapper;

    @Value("${psp.hmac-secret}")
    private String hmacSecret;

    /**
     * The body is taken as a String (raw bytes), because the signature is calculated over exactly what the PSP sent.
     * It is turned into a PspWebhook only after the signature is checked.
     */
    @PostMapping("/api/psp-webhook/payments")
    public void receive(@RequestHeader("X-PSP-Timestamp") String timestamp,
                        @RequestHeader("X-PSP-Signature") String signature,
                        @RequestBody String rawBody) {
        if (!validSignature(timestamp, signature, rawBody)) {
            log.warn("Rejected PSP webhook: invalid signature or too old");
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid signature");
        }
        // a bad body is answered with 400 (not 500), so the PSP knows that sending it again will not help
        PspWebhook webhook;
        try {
            webhook = jsonMapper.readValue(rawBody, PspWebhook.class);
        } catch (JacksonException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid webhook body");
        }
        if (webhook.merchantOrderId() == null || webhook.status() == null || webhook.amount() == null
                || webhook.currency() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Missing webhook fields");
        }
        try {
            new BigDecimal(webhook.amount());
        } catch (NumberFormatException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid amount");
        }
        paymentResultService.handle(webhook);
    }

    private boolean validSignature(String timestamp, String signature, String rawBody) {
        long sentAt;
        try {
            sentAt = Long.parseLong(timestamp);
        } catch (NumberFormatException e) {
            return false;
        }
        if (Math.abs(Instant.now().getEpochSecond() - sentAt) > MAX_AGE_SECONDS) {
            return false;
        }
        String expected = "sha256=" + hmacSha256(hmacSecret, timestamp + "." + rawBody);
        // constant-time comparison, so an attacker cannot guess the signature byte by byte from response times
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                signature.getBytes(StandardCharsets.UTF_8));
    }

    /** hex(HMAC-SHA256(secret, data)) - also used by the mock PSP to sign its webhooks. */
    static String hmacSha256(String secret, String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("HMAC-SHA256 is not available", e);
        }
    }
}
