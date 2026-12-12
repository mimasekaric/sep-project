package com.sep.qrplugin.payment;

import java.time.Duration;
import java.time.Instant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;

/**
 * Sequence 2, steps 12-13: the bank does not tell the PSP when a QR code is paid, so every few seconds the plug-in
 * asks the bank about each open QR payment ("loop while the status is not final or the time is not up").
 * A final status (RESERVED, DECLINED, EXPIRED, ERROR) goes to transaction-service, the same way as the card
 * plug-in forwards the bank's notification; from there the PSP sends the webhook to the merchant.
 */
@Component
public class QrStatusChecker {

    private static final Logger log = LoggerFactory.getLogger(QrStatusChecker.class);

    /** A payment the bank still does not know this long after its expiry is given up. */
    private static final Duration GIVE_UP_AFTER = Duration.ofMinutes(5);

    private final OpenQrPayments openPayments;
    private final BankClient bankClient;
    private final TransactionServiceClient transactionService;

    public QrStatusChecker(OpenQrPayments openPayments, BankClient bankClient,
                           TransactionServiceClient transactionService) {
        this.openPayments = openPayments;
        this.bankClient = bankClient;
        this.transactionService = transactionService;
    }

    @Scheduled(fixedDelayString = "${qr.status-check-every}")
    public void checkOpenPayments() {
        for (OpenQrPayments.OpenPayment payment : openPayments.all()) {
            try {
                check(payment);
            } catch (RestClientException | BankUnavailableException e) {
                // bank or transaction-service is down: keep the payment, the next round asks again
                log.warn("QR status of STAN {} not checked, will retry: {}", payment.stan(), e.getMessage());
            }
        }
    }

    private void check(OpenQrPayments.OpenPayment payment) {
        BankResult result = bankClient.status(payment.bankMerchantId(), payment.stan());
        if (result == null) {
            if (Instant.now().isAfter(payment.expiresAt().plus(GIVE_UP_AFTER))) {
                log.warn("Bank does not know QR payment STAN {}, giving up", payment.stan());
                openPayments.remove(payment.stan());
            }
            return;
        }
        if ("CREATED".equals(result.status())) {
            return; // not paid yet; after its expiry the bank answers EXPIRED
        }
        String pspStatus = transactionService.forwardBankResult(result);
        openPayments.remove(payment.stan());
        log.info("QR payment STAN {} finished at the bank: {} (PSP status {})", payment.stan(), result.status(),
            pspStatus);
    }
}
