package com.sep.bankservice.payment;

/**
 * Result shown to the buyer's browser: status and the PSP page to return to (sequence 1, step 12).
 */
public record PaymentResultResponse(PaymentStatus status, String returnUrl) {
}
