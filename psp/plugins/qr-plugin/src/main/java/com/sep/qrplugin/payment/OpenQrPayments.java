package com.sep.qrplugin.payment;

import java.time.Instant;
import java.util.Collection;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

/**
 * QR payments that are not finished yet, so QrStatusChecker knows which ones to ask the bank about.
 * Kept in memory (STAN -> payment): after a restart of the plug-in this list is empty, and the PSP's own status
 * check (special case 2, final defense) has to find those payments.
 */
@Component
public class OpenQrPayments {

    /** @param expiresAt until when the buyer can pay; after that the bank answers EXPIRED */
    public record OpenPayment(String bankMerchantId, Long stan, Instant expiresAt) {
    }

    private final Map<Long, OpenPayment> payments = new ConcurrentHashMap<>();

    public void add(OpenPayment payment) {
        payments.put(payment.stan(), payment);
    }

    public void remove(Long stan) {
        payments.remove(stan);
    }

    public Collection<OpenPayment> all() {
        return payments.values();
    }
}
