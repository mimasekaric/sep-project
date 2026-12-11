package com.sep.transactionservice.result;

import java.time.Instant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sep.transactionservice.checkout.TransactionNotFoundException;
import com.sep.transactionservice.outbox.OutboxEvent;
import com.sep.transactionservice.outbox.OutboxEventRepository;
import com.sep.transactionservice.transaction.PaymentTransaction;
import com.sep.transactionservice.transaction.PaymentTransactionRepository;
import com.sep.transactionservice.transaction.TransactionHistory;
import com.sep.transactionservice.transaction.TransactionHistoryRepository;
import com.sep.transactionservice.transaction.TransactionStatus;

import tools.jackson.databind.json.JsonMapper;

/**
 * Final status from the bank (sequence 1, steps 10-11). Status, history row and the message for the merchant
 * are saved in ONE database transaction (transactional outbox): the message can never be lost (spec case 2).
 */
@Service
public class PaymentResultService {

    private static final Logger log = LoggerFactory.getLogger(PaymentResultService.class);
    private static final Logger audit = LoggerFactory.getLogger("AUDIT");

    private final PaymentTransactionRepository transactions;
    private final TransactionHistoryRepository history;
    private final OutboxEventRepository outbox;
    private final JsonMapper json;

    public PaymentResultService(PaymentTransactionRepository transactions, TransactionHistoryRepository history,
                                OutboxEventRepository outbox, JsonMapper json) {
        this.transactions = transactions;
        this.history = history;
        this.outbox = outbox;
        this.json = json;
    }

    @Transactional
    public TransactionStatus applyBankResult(BankResult result) {
        PaymentTransaction t = transactions.findByStan(result.stan())
            .orElseThrow(TransactionNotFoundException::new);
        TransactionStatus newStatus = fromBankStatus(result.status());

        // only a PENDING transaction changes; a repeated message of the bank changes nothing
        if (t.getStatus() != TransactionStatus.PENDING) {
            log.info("Transaction {} is already {}, bank result {} ignored", t.getPublicId(), t.getStatus(),
                result.status());
            return t.getStatus();
        }

        t.setStatus(newStatus);
        t.setGlobalTransactionId(result.globalTransactionId());
        t.setAcquirerTimestamp(result.acquirerTimestamp());
        if (t.getPaymentId() == null) {
            t.setPaymentId(result.paymentId());
        }

        TransactionHistory h = new TransactionHistory();
        h.setTransaction(t);
        h.setStatus(newStatus);
        history.save(h);

        OutboxEvent event = new OutboxEvent();
        event.setTransaction(t);
        event.setPayload(json.writeValueAsString(new PaymentStatusEvent(
            t.getMerchantId(), t.getMerchantOrderId(), t.getPublicId(), newStatus.name(),
            t.getAmount(), t.getCurrency(), t.getPaymentMethod(), t.getGlobalTransactionId(), Instant.now())));
        event.setSent(false);
        outbox.save(event);

        audit.info("event.action=transaction-status event.outcome={} transaction.id={} merchant.id={} stan={}",
            newStatus, t.getPublicId(), t.getMerchantId(), t.getStan());
        return newStatus;
    }

    /** Bank status -> PSP status (format F). RESERVED = funds reserved = the purchase is done (spec note). */
    static TransactionStatus fromBankStatus(String bankStatus) {
        return switch (bankStatus) {
            case "RESERVED" -> TransactionStatus.SUCCESS;
            case "DECLINED" -> TransactionStatus.FAILED;
            case "EXPIRED" -> TransactionStatus.EXPIRED;
            default -> TransactionStatus.ERROR;
        };
    }
}
