package com.sep.qrplugin.payment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;

import org.junit.jupiter.api.Test;

class QrStatusCheckerTest {

    private final OpenQrPayments open = new OpenQrPayments();
    private final BankClient bank = mock(BankClient.class);
    private final TransactionServiceClient transactionService = mock(TransactionServiceClient.class);
    private final QrStatusChecker checker = new QrStatusChecker(open, bank, transactionService);

    private static BankResult result(String status) {
        return new BankResult(104233L, "pay-1", status, "GTX-1", Instant.now());
    }

    private void openPayment(Instant expiresAt) {
        open.add(new OpenQrPayments.OpenPayment("ACQ-100001", 104233L, expiresAt));
    }

    @Test
    void notPaidYetStaysOpen() {
        openPayment(Instant.now().plusSeconds(600));
        when(bank.status("ACQ-100001", 104233L)).thenReturn(new BankResult(104233L, "pay-1", "CREATED", null, null));

        checker.checkOpenPayments();

        verify(transactionService, never()).forwardBankResult(any());
        assertEquals(1, open.all().size());
    }

    @Test
    void paidIsForwardedAndClosed() {
        openPayment(Instant.now().plusSeconds(600));
        BankResult reserved = result("RESERVED");
        when(bank.status("ACQ-100001", 104233L)).thenReturn(reserved);

        checker.checkOpenPayments();

        verify(transactionService).forwardBankResult(reserved);
        assertEquals(0, open.all().size());
    }

    @Test
    void transactionServiceDownKeepsThePaymentForTheNextRound() {
        openPayment(Instant.now().plusSeconds(600));
        BankResult reserved = result("RESERVED");
        when(bank.status("ACQ-100001", 104233L)).thenReturn(reserved);
        when(transactionService.forwardBankResult(reserved))
            .thenThrow(new BankUnavailableException("transaction-service is not available", null));

        checker.checkOpenPayments();

        assertEquals(1, open.all().size());
    }

    @Test
    void unknownAtTheBankIsGivenUpOnlyLongAfterItsExpiry() {
        openPayment(Instant.now().minusSeconds(60));
        when(bank.status("ACQ-100001", 104233L)).thenReturn(null);
        checker.checkOpenPayments();
        assertEquals(1, open.all().size(), "1 minute after expiry: still asking");

        open.remove(104233L);
        openPayment(Instant.now().minusSeconds(600));
        checker.checkOpenPayments();
        assertEquals(0, open.all().size(), "10 minutes after expiry: given up");
    }
}
