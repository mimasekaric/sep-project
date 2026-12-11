package com.sep.transactionservice.result;

import java.time.Instant;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Final status of a bank payment (spec step 6, sequence 1 step 10): STAN, status,
 * GLOBAL_TRANSACTION_ID and ACQUIRER_TIMESTAMP. status is the bank's: RESERVED, DECLINED, EXPIRED, ERROR.
 */
public record BankResult(
    @NotNull Long stan,
    @NotBlank String paymentId,
    @NotBlank String status,
    @NotBlank String globalTransactionId,
    @NotNull Instant acquirerTimestamp
) {
}
