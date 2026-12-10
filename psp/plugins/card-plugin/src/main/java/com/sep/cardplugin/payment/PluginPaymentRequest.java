package com.sep.cardplugin.payment;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

/**
 * Request from transaction-service (format D). config holds the merchant's bank MERCHANT_ID (bankMerchantId).
 */
public record PluginPaymentRequest(
    @NotNull UUID transactionId,
    @NotNull Map<String, String> config,
    @NotNull @Positive BigDecimal amount,
    @NotBlank @Pattern(regexp = "[A-Z]{3}") String currency,
    @NotNull Long stan,
    @NotNull Instant pspTimestamp
) {
}
