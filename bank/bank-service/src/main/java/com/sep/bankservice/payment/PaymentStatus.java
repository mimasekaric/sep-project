package com.sep.bankservice.payment;

/**
 * Status of a bank payment. RESERVED = funds reserved, the purchase is complete (spec note). Extend as needed.
 */
public enum PaymentStatus {
    CREATED, RESERVED, DECLINED, EXPIRED, ERROR, REFUNDED
}
