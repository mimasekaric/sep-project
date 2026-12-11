package com.sep.transactionservice.payment;

import java.math.RoundingMode;
import java.time.Instant;

import org.springframework.stereotype.Service;

import com.sep.transactionservice.checkout.TransactionNotFoundException;
import com.sep.transactionservice.merchant.MerchantClient;
import com.sep.transactionservice.transaction.PaymentTransaction;
import com.sep.transactionservice.transaction.PaymentTransactionRepository;
import com.sep.transactionservice.transaction.TransactionStatus;

/**
 * Status check for the merchant (payment-contracts.md, section 5, special case 5): used when the webhook is late
 * or lost. The merchant authenticates with its API key, like at init, and sees only its own transactions.
 */
@Service
public class PaymentStatusService {

    private final MerchantClient merchantClient;
    private final PaymentTransactionRepository transactions;

    public PaymentStatusService(MerchantClient merchantClient, PaymentTransactionRepository transactions) {
        this.merchantClient = merchantClient;
        this.transactions = transactions;
    }

    /** Looks the transaction up by merchantOrderId, or by globalTransactionId if merchantOrderId is not given. */
    public PaymentStatusResponse status(String merchantId, String apiKey, String merchantOrderId,
                                        String globalTransactionId) {
        merchantClient.verify(merchantId, apiKey); // InvalidMerchantCredentialsException -> 401

        PaymentTransaction t;
        if (merchantOrderId != null && !merchantOrderId.isBlank()) {
            t = transactions.findByMerchantIdAndMerchantOrderId(merchantId, merchantOrderId)
                .orElseThrow(TransactionNotFoundException::new);
        } else if (globalTransactionId != null && !globalTransactionId.isBlank()) {
            t = transactions.findByMerchantIdAndGlobalTransactionId(merchantId, globalTransactionId)
                .orElseThrow(TransactionNotFoundException::new);
        } else {
            throw new TransactionNotFoundException();
        }

        return new PaymentStatusResponse(t.getPublicId(), t.getMerchantId(), t.getMerchantOrderId(),
            statusOf(t).name(), t.getAmount().setScale(2, RoundingMode.HALF_UP).toPlainString(), t.getCurrency(),
            t.getPaymentMethod(), t.getGlobalTransactionId(), Instant.now());
    }

    /**
     * A transaction the buyer never started paying is reported as EXPIRED after its expiry time, so the merchant
     * can close the order. PENDING is not changed: the bank may still be working on it.
     */
    static TransactionStatus statusOf(PaymentTransaction t) {
        if (t.getStatus() == TransactionStatus.CREATED && t.getExpiresAt().isBefore(Instant.now())) {
            return TransactionStatus.EXPIRED;
        }
        return t.getStatus();
    }
}
