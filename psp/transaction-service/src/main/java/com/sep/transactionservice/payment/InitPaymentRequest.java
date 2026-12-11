package com.sep.transactionservice.payment;

import java.math.BigDecimal;
import java.time.Instant;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * Transaction initialization sent by a merchant (spec Table 1).
 * SUCCESS/FAILED/ERROR URLs are not sent: they are stored per client in client-db (Table 1, note b).
 * The API key is not part of the body: it comes in the X-API-Key header.
 */
public record InitPaymentRequest(

    @NotBlank @Size(max = 50)
    String merchantId,

    @NotBlank @Size(max = 100)
    String merchantOrderId,

    @NotNull @Positive @Digits(integer = 10, fraction = 2)
    BigDecimal amount,

    @NotBlank @Pattern(regexp = "[A-Z]{3}")
    String currency,

    @NotNull
    Instant merchantTimestamp
) {
}
