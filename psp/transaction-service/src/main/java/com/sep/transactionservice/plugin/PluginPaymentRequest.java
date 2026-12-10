package com.sep.transactionservice.plugin;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * Request to a payment plug-in (format D). Same shape for every plug-in (CARD, QR, ...).
 * config = the merchant's settings for this method, e.g. {"bankMerchantId": "ACQ-100001"}.
 */
public record PluginPaymentRequest(
    UUID transactionId,
    Map<String, String> config,
    BigDecimal amount,
    String currency,
    Long stan,
    Instant pspTimestamp
) {
}
