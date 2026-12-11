package com.sep.transactionservice.checkout;

import com.sep.transactionservice.transaction.TransactionStatus;

/**
 * Where the buyer goes after the bank (sequence 1, step 13). redirectUrl is null while the status is
 * still PENDING: the result page waits and asks again.
 */
public record CheckoutResultResponse(TransactionStatus status, String redirectUrl) {
}
