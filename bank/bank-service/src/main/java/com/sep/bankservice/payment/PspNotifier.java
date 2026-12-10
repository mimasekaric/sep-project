package com.sep.bankservice.payment;

import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Tells the PSP the final status of a card payment (spec step 6).
 * Called after the payment is committed. The injected builder presents the bank-service certificate (mTLS),
 * so the card plug-in knows the result really comes from the bank.
 */
@Component
public class PspNotifier {

    private static final Logger log = LoggerFactory.getLogger(PspNotifier.class);

    private final PaymentRepository payments;
    private final RestClient restClient;
    private final String callbackUrl;

    public PspNotifier(PaymentRepository payments, RestClient.Builder restClientBuilder,
                       @Value("${bank.psp-card-callback-url}") String callbackUrl) {
        this.payments = payments;
        this.restClient = restClientBuilder.build();
        this.callbackUrl = callbackUrl;
    }

    public void notifyResult(UUID paymentId) {
        Payment p = payments.findById(paymentId).orElse(null);
        // only finished card payments; QR status is checked by the PSP itself (sequence 2)
        if (p == null || p.getMethod() != PaymentMethod.CARD || p.getStatus() == PaymentStatus.CREATED) {
            return;
        }
        PspResultNotice notice = new PspResultNotice(p.getStan(), p.getPaymentId().toString(),
            p.getStatus().name(), p.getGlobalTransactionId(), p.getAcquirerTimestamp());
        try {
            restClient.post().uri(callbackUrl).body(notice).retrieve().toBodilessEntity();
            log.info("PSP notified: STAN {} {}", p.getStan(), p.getStatus());
        } catch (RestClientException e) {
            // the payment stays valid; the PSP can still ask for the status (sequence 1, steps 16-17)
            log.warn("PSP was not notified for STAN {}: {}", p.getStan(), e.getMessage());
        }
    }
}
