package com.sep.cardplugin.payment;

import java.math.BigDecimal;
import java.time.Instant;


public record BankPaymentRequest(
    String merchantId,
    BigDecimal amount,
    String currency,
    Long stan,
    Instant pspTimestamp,
    String method
) {
}
