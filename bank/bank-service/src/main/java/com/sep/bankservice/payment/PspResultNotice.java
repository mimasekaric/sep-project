package com.sep.bankservice.payment;

import java.time.Instant;

/**
 * Final status sent to the PSP (spec step 6, format F): STAN, PAYMENT_ID, status,
 * GLOBAL_TRANSACTION_ID and ACQUIRER_TIMESTAMP. Never card data.
 */
public record PspResultNotice(
    Long stan,
    String paymentId,
    String status,
    String globalTransactionId,
    Instant acquirerTimestamp
) {
}
