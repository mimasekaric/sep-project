package com.sep.bankservice.payment;

import java.time.Instant;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sep.bankservice.merchant.MerchantRepository;

/**
 * The buyer's payment form at the bank (spec step 4).
 */
@Service
public class PaymentFormService {

    private final PaymentRepository payments;
    private final MerchantRepository merchants;

    public PaymentFormService(PaymentRepository payments, MerchantRepository merchants) {
        this.payments = payments;
        this.merchants = merchants;
    }

    /** readOnly transaction: merchant -> account -> customer (ER: trgovac -> racun -> klijent_banke) is loaded lazily. */
    @Transactional(readOnly = true)
    public PaymentFormResponse getForm(UUID paymentId) {
        Payment p = payments.findById(paymentId).orElseThrow(BankException::paymentNotFound);
        String merchantName = merchants.findByMerchantId(p.getMerchantId())
            .map(m -> m.getAccount().getCustomer().getName())
            .orElse(p.getMerchantId());
        return new PaymentFormResponse(p.getPaymentId(), merchantName, p.getAmount(), p.getCurrency(),
            effectiveStatus(p), p.getExpiresAt());
    }

    /** A form that is still CREATED after expires_at is shown as EXPIRED (spec 4d). */
    static PaymentStatus effectiveStatus(Payment p) {
        if (p.getStatus() == PaymentStatus.CREATED && p.getExpiresAt().isBefore(Instant.now())) {
            return PaymentStatus.EXPIRED;
        }
        return p.getStatus();
    }
}
