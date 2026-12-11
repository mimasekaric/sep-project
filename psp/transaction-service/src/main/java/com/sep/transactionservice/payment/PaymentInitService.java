package com.sep.transactionservice.payment;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import com.sep.transactionservice.merchant.MerchantClient;
import com.sep.transactionservice.merchant.MerchantInfo;
import com.sep.transactionservice.transaction.PaymentTransaction;
import com.sep.transactionservice.transaction.PaymentTransactionRepository;
import com.sep.transactionservice.transaction.TransactionHistory;
import com.sep.transactionservice.transaction.TransactionHistoryRepository;
import com.sep.transactionservice.transaction.TransactionStatus;

/**
 * Transaction initialization (spec Table 1, sequence 1 steps 2-3).
 * Idempotent: the same merchantId + merchantOrderId always returns the same transaction (spec case 4).
 */
@Service
public class PaymentInitService {

    private static final Logger log = LoggerFactory.getLogger(PaymentInitService.class);

    private final MerchantClient merchantClient;
    private final PaymentTransactionRepository transactions;
    private final TransactionHistoryRepository history;
    private final TransactionTemplate tx;
    private final String checkoutUrl;
    private final Duration transactionTtl;

    public PaymentInitService(MerchantClient merchantClient,
                              PaymentTransactionRepository transactions,
                              TransactionHistoryRepository history,
                              TransactionTemplate tx,
                              @Value("${psp.checkout-url}") String checkoutUrl,
                              @Value("${psp.transaction-ttl}") Duration transactionTtl) {
        this.merchantClient = merchantClient;
        this.transactions = transactions;
        this.history = history;
        this.tx = tx;
        this.checkoutUrl = checkoutUrl;
        this.transactionTtl = transactionTtl;
    }

    public InitPaymentResult init(InitPaymentRequest request, String apiKey) {
        // 1. merchant + API key (throws InvalidMerchantCredentialsException -> 401)
        MerchantInfo merchant = merchantClient.verify(request.merchantId(), apiKey);

        // 2. the buyer must have at least one way to pay
        if (merchant.paymentMethods().isEmpty()) {
            throw new NoActivePaymentMethodException();
        }

        // 3. idempotency: same merchantOrderId -> same transaction
        Optional<PaymentTransaction> existing =
            transactions.findByMerchantIdAndMerchantOrderId(request.merchantId(), request.merchantOrderId());
        if (existing.isPresent()) {
            return new InitPaymentResult(toResponse(sameOrConflict(existing.get(), request)), false);
        }

        // 4. new transaction
        try {
            PaymentTransaction created = tx.execute(status -> create(request));
            log.info("Transaction {} created for merchant {} order {}",
                created.getPublicId(), created.getMerchantId(), created.getMerchantOrderId());
            return new InitPaymentResult(toResponse(created), true);
        } catch (DataIntegrityViolationException e) {
            // 5. a request with the same merchantOrderId was saved at the same moment (double click)
            PaymentTransaction other = transactions
                .findByMerchantIdAndMerchantOrderId(request.merchantId(), request.merchantOrderId())
                .orElseThrow(() -> e);
            return new InitPaymentResult(toResponse(sameOrConflict(other, request)), false);
        }
    }

    /** Runs inside one database transaction: the transaction and its first history row are saved together. */
    private PaymentTransaction create(InitPaymentRequest request) {
        PaymentTransaction t = new PaymentTransaction();
        t.setPublicId(UUID.randomUUID());
        t.setMerchantId(request.merchantId());
        t.setMerchantOrderId(request.merchantOrderId());
        t.setMerchantTimestamp(request.merchantTimestamp());
        t.setAmount(request.amount());
        t.setCurrency(request.currency());
        t.setStatus(TransactionStatus.CREATED);
        t.setExpiresAt(Instant.now().plus(transactionTtl));
        // flush now, so that a duplicate merchantOrderId fails here and not later
        transactions.saveAndFlush(t);

        TransactionHistory h = new TransactionHistory();
        h.setTransaction(t);
        h.setStatus(TransactionStatus.CREATED);
        history.save(h);
        return t;
    }

    /** The amount and currency of an order can never change (spec case 1). */
    private PaymentTransaction sameOrConflict(PaymentTransaction t, InitPaymentRequest request) {
        boolean sameAmount = t.getAmount().compareTo(request.amount()) == 0;
        boolean sameCurrency = t.getCurrency().equals(request.currency());
        if (!sameAmount || !sameCurrency) {
            throw new PaymentRequestConflictException();
        }
        return t;
    }

    private InitPaymentResponse toResponse(PaymentTransaction t) {
        return new InitPaymentResponse(t.getPublicId(), checkoutUrl + "/" + t.getPublicId(),
            t.getStatus(), t.getExpiresAt());
    }
}
