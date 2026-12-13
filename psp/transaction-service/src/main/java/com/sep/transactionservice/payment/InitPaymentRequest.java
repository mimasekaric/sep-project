package com.sep.transactionservice.payment;

import java.math.BigDecimal;
import java.time.Instant;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;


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
