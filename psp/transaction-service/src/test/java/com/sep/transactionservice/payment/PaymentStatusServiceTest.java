package com.sep.transactionservice.payment;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;

import org.junit.jupiter.api.Test;

import com.sep.transactionservice.transaction.PaymentTransaction;
import com.sep.transactionservice.transaction.TransactionStatus;

class PaymentStatusServiceTest {

    private static PaymentTransaction transaction(TransactionStatus status, Instant expiresAt) {
        PaymentTransaction t = new PaymentTransaction();
        t.setStatus(status);
        t.setExpiresAt(expiresAt);
        return t;
    }

    @Test
    void createdAndExpiredIsReportedAsExpired() {
        PaymentTransaction t = transaction(TransactionStatus.CREATED, Instant.now().minusSeconds(60));
        assertEquals(TransactionStatus.EXPIRED, PaymentStatusService.statusOf(t));
    }

    @Test
    void createdAndNotYetExpiredStaysCreated() {
        PaymentTransaction t = transaction(TransactionStatus.CREATED, Instant.now().plusSeconds(60));
        assertEquals(TransactionStatus.CREATED, PaymentStatusService.statusOf(t));
    }

    @Test
    void pendingIsNotExpiredBecauseTheBankMayStillAnswer() {
        PaymentTransaction t = transaction(TransactionStatus.PENDING, Instant.now().minusSeconds(60));
        assertEquals(TransactionStatus.PENDING, PaymentStatusService.statusOf(t));
    }
}
