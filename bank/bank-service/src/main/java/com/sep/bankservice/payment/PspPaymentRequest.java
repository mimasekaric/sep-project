package com.sep.bankservice.payment;

import java.math.BigDecimal;
import java.time.Instant;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;


public record PspPaymentRequest(
    @NotBlank String merchantId,
    @NotNull @Positive @Digits(integer = 10, fraction = 2) BigDecimal amount,
    @NotBlank @Pattern(regexp = "[A-Z]{3}") String currency,
    @NotNull @Positive Long stan,
    @NotNull Instant pspTimestamp,
    @NotNull PaymentMethod method
) {
}
