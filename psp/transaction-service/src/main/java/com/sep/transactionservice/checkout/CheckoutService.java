package com.sep.transactionservice.checkout;

import java.time.Instant;
import java.util.List;
import java.util.UUID;


import com.sep.transactionservice.merchant.PaymentMethodInfo;
import com.sep.transactionservice.plugin.PluginClient;
import com.sep.transactionservice.plugin.PluginPaymentRequest;
import com.sep.transactionservice.plugin.PluginPaymentResponse;
import com.sep.transactionservice.transaction.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.sep.transactionservice.merchant.MerchantClient;
import com.sep.transactionservice.merchant.MerchantInfo;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.util.UriComponentsBuilder;


@Service
public class CheckoutService {

    private static final Logger log = LoggerFactory.getLogger(CheckoutService.class);

    private final PaymentTransactionRepository transactions;
    private final TransactionHistoryRepository history;
    private final MerchantClient merchantClient;
    private final PluginClient pluginClient;
    private final TransactionTemplate tx;

    public CheckoutService(PaymentTransactionRepository transactions,
                           TransactionHistoryRepository history,
                           MerchantClient merchantClient,
                           PluginClient pluginClient,
                           TransactionTemplate tx) {
        this.transactions = transactions;
        this.history = history;
        this.merchantClient = merchantClient;
        this.pluginClient = pluginClient;
        this.tx = tx;
    }

    public CheckoutResponse getCheckout(UUID transactionId) {
        PaymentTransaction t = findTransaction(transactionId);
        MerchantInfo merchant = merchantClient.getMerchant(t.getMerchantId());
        TransactionStatus status = effectiveStatus(t);

        // payment methods only while the buyer can still pay
        List<String> methods = isOpen(status) ? merchant.paymentMethodCodes() : List.of();

        return new CheckoutResponse(t.getPublicId(), merchant.merchantName(), t.getAmount(), t.getCurrency(),
            status, t.getExpiresAt(), methods);
    }

    public CheckoutResultResponse getResult(String paymentId) {
        PaymentTransaction t = transactions.findByPaymentId(paymentId)
            .orElseThrow(TransactionNotFoundException::new);
        TransactionStatus status = effectiveStatus(t);
        if (status == TransactionStatus.PENDING || status == TransactionStatus.CREATED) {
            return new CheckoutResultResponse(status, null);
        }

        MerchantInfo merchant = merchantClient.getMerchant(t.getMerchantId());
        String target = switch (status) {
            case SUCCESS -> merchant.successUrl();
            case ERROR -> merchant.errorUrl();
            default -> merchant.failedUrl();   // FAILED, EXPIRED, CANCELLED
        };
        String redirectUrl = UriComponentsBuilder.fromUriString(target)
            .queryParam("merchantOrderId", t.getMerchantOrderId())
            .encode()
            .build()
            .toUriString();
        return new CheckoutResultResponse(status, redirectUrl);
    }


    public ChooseMethodResponse chooseMethod(UUID transactionId, String method) {
        PaymentTransaction t = findTransaction(transactionId);
        checkCanPay(t, method);

        MerchantInfo merchant = merchantClient.getMerchant(t.getMerchantId());
        PaymentMethodInfo paymentMethod = merchant.findPaymentMethod(method)
            .orElseThrow(CheckoutException::methodNotAvailable);

        // first click: STAN + PENDING. Two clicks at the same moment: the second one reuses the first STAN.
        if (t.getStan() == null) {
            try {
                t = tx.execute(status -> assignStan(transactionId, method));
            } catch (ObjectOptimisticLockingFailureException e) {
                t = findTransaction(transactionId);
            }
            checkCanPay(t, method);
        }

        // Outside a database transaction: the call can take seconds.
        // If it fails, the transaction stays PENDING with its STAN and the buyer can simply click again.
        PluginPaymentResponse answer = pluginClient.startPayment(method, new PluginPaymentRequest(
            t.getPublicId(), paymentMethod.config(), t.getAmount(), t.getCurrency(),
            t.getStan(), t.getPspTimestamp()));

        savePaymentId(transactionId, answer.paymentId());
        return new ChooseMethodResponse(answer.paymentUrl());
    }


    private void checkCanPay(PaymentTransaction t, String method) {
        TransactionStatus status = effectiveStatus(t);
        if (status == TransactionStatus.EXPIRED) {
            throw CheckoutException.expired();
        }
        if (!isOpen(status)) {
            throw CheckoutException.notPayable();
        }
        if (t.getPaymentMethod() != null && !t.getPaymentMethod().equals(method)) {
            throw CheckoutException.methodAlreadyChosen();
        }
    }

    /** CREATED -> PENDING with a new STAN. @Version rejects a second concurrent change of the same row. */
    private PaymentTransaction assignStan(UUID transactionId, String method) {
        PaymentTransaction t = findTransaction(transactionId);
        if (t.getStan() != null) {
            return t;
        }
        t.setStan(transactions.nextStan());
        t.setPspTimestamp(Instant.now());
        t.setPaymentMethod(method);
        t.setStatus(TransactionStatus.PENDING);

        TransactionHistory h = new TransactionHistory();
        h.setTransaction(t);
        h.setStatus(TransactionStatus.PENDING);
        history.save(h);

        log.info("Transaction {} PENDING, method {}, STAN {}", t.getPublicId(), method, t.getStan());
        return t;
    }


    private void savePaymentId(UUID transactionId, String paymentId) {
        try {
            tx.executeWithoutResult(status -> {
                PaymentTransaction t = findTransaction(transactionId);
                if (t.getPaymentId() == null) {
                    t.setPaymentId(paymentId);
                }
            });
        } catch (ObjectOptimisticLockingFailureException e) {
            // a parallel click saved the same PAYMENT_ID first
        }
    }

    PaymentTransaction findTransaction(UUID transactionId) {
        return transactions.findByPublicId(transactionId).orElseThrow(TransactionNotFoundException::new);
    }


    static TransactionStatus effectiveStatus(PaymentTransaction t) {
        if (isOpen(t.getStatus()) && t.getExpiresAt().isBefore(Instant.now())) {
            return TransactionStatus.EXPIRED;
        }
        return t.getStatus();
    }

    static boolean isOpen(TransactionStatus status) {
        return status == TransactionStatus.CREATED || status == TransactionStatus.PENDING;
    }
}
