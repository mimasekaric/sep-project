package com.sep.bankservice.payment;

import java.time.Instant;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Status of a payment for the PSP (payment-contracts.md, section 3.3). The QR plug-in asks this until the status is
 * final (sequence 2, steps 12-13); the card plug-in can use it when the bank's notification is missing.
 */
@Service
public class PspStatusService {

    private static final Logger audit = LoggerFactory.getLogger("AUDIT");

    private final PaymentRepository payments;

    public PspStatusService(PaymentRepository payments) {
        this.payments = payments;
    }

    /** 404 if the payment does not exist (the create request never arrived, so the PSP may create it again). */
    @Transactional
    public PspResultNotice status(String merchantId, Long stan) {
        Payment found = payments.findByMerchantIdAndStan(merchantId, stan).orElseThrow(BankException::paymentNotFound);
        Payment p = found;
        if (found.getStatus() == PaymentStatus.CREATED && found.getExpiresAt().isBefore(Instant.now())) {
            // nobody paid in time: the payment is closed for good, so a late payment can no longer go through.
            // Locked like a payment, so it cannot expire and be paid at the same moment.
            p = payments.findForUpdate(found.getPaymentId()).orElseThrow(BankException::paymentNotFound);
            if (p.getStatus() == PaymentStatus.CREATED) {
                p.setStatus(PaymentStatus.EXPIRED);
                p.setGlobalTransactionId("GTX-" + UUID.randomUUID());
                p.setAcquirerTimestamp(Instant.now());
                audit.info("event.action=payment-expired event.outcome=failure payment.id={} merchant.id={} stan={}",
                    p.getPaymentId(), p.getMerchantId(), p.getStan());
            }
        }
        return new PspResultNotice(p.getStan(), p.getPaymentId().toString(), p.getStatus().name(),
            p.getGlobalTransactionId(), p.getAcquirerTimestamp());
    }
}
