package com.sep.transactionservice.checkout;

import com.sep.transactionservice.transaction.TransactionStatus;


public record CheckoutResultResponse(TransactionStatus status, String redirectUrl) {
}
