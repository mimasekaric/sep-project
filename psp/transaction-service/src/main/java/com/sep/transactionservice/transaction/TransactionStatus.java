package com.sep.transactionservice.transaction;

/**
 * Status of a PSP transaction. Extend as needed.
 */
public enum TransactionStatus {
    CREATED, PENDING, SUCCESS, FAILED, ERROR, EXPIRED, CANCELLED, REFUNDED
}
