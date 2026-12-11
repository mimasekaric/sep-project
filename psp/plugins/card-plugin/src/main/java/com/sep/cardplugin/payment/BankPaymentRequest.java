package com.sep.cardplugin.payment;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Request to the acquirer bank for PAYMENT_URL and PAYMENT_ID (spec Table 2, format E).
 * merchantId is the MERCHANT_ID agreed between the bank and the PSP (e.g. ACQ-100001),
 * not the merchant's PSP id (PARKING-001).
 */
public record BankPaymentRequest(
    String merchantId,
    BigDecimal amount,
    String currency,
    Long stan,
    Instant pspTimestamp,
    String method
) {
}
