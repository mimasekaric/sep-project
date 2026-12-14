package com.sep.cardplugin.payment;

import java.time.Instant;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;


public record BankResult(
    @NotNull Long stan,
    @NotBlank String paymentId,
    @NotBlank String status,
    @NotBlank String globalTransactionId,
    @NotNull Instant acquirerTimestamp
) {
}
