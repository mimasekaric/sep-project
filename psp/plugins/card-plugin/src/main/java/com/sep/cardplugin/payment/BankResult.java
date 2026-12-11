package com.sep.cardplugin.payment;

import java.time.Instant;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Final status from the bank (format F), forwarded unchanged to transaction-service.
 */
public record BankResult(
    @NotNull Long stan,
    @NotBlank String paymentId,
    @NotBlank String status,
    @NotBlank String globalTransactionId,
    @NotNull Instant acquirerTimestamp
) {
}
