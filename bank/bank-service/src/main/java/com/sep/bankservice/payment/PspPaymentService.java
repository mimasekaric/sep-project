package com.sep.bankservice.payment;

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

import com.sep.bankservice.exchangerate.ExchangeRateService;
import com.sep.bankservice.merchant.MerchantRepository;

/**
 * Creates the payment the PSP asks for (spec step 3). Idempotent on MERCHANT_ID + STAN:
 * a repeated request of the PSP returns the same payment and page, never a second one.
 */
@Service
public class PspPaymentService {

    private static final Logger log = LoggerFactory.getLogger(PspPaymentService.class);

    private final PaymentRepository payments;
    private final MerchantRepository merchants;
    private final TransactionTemplate tx;
    private final String paymentFormUrl;
    private final Duration paymentTtl;
    private final ExchangeRateService exchangeRates;
    private final String qrPageUrl;

    public PspPaymentService(PaymentRepository payments,
                             MerchantRepository merchants,
                             TransactionTemplate tx,
                             @Value("${bank.payment-form-url}") String paymentFormUrl,
                             @Value("${bank.payment-ttl}") Duration paymentTtl,
                             ExchangeRateService exchangeRates,
                             @Value("${bank.qr-page-url}") String qrPageUrl) {
        this.payments = payments;
        this.merchants = merchants;
        this.tx = tx;
        this.paymentFormUrl = paymentFormUrl;
        this.paymentTtl = paymentTtl;
        this.exchangeRates = exchangeRates;
        this.qrPageUrl = qrPageUrl;
    }

    /** created = false when the same MERCHANT_ID + STAN already exists. */
    public record Result(PspPaymentResponse response, boolean created) {
    }

    public Result createPayment(PspPaymentRequest request) {
        // spec step 3a: the MERCHANT_ID must be a merchant contracted with this bank
        if (merchants.findByMerchantId(request.merchantId()).isEmpty()) {
            throw BankException.unknownMerchant();
        }

        Optional<Payment> existing = payments.findByMerchantIdAndStan(request.merchantId(), request.stan());
        if (existing.isPresent()) {
            return new Result(toResponse(sameOrConflict(existing.get(), request)), false);
        }

        try {
            Payment created = tx.execute(status -> create(request));
            log.info("Payment {} created for merchant {} STAN {}",
                created.getPaymentId(), created.getMerchantId(), created.getStan());
            return new Result(toResponse(created), true);
        } catch (DataIntegrityViolationException e) {
            // the same request arrived twice at the same moment: UNIQUE (merchant_id, stan) kept only one
            Payment other = payments.findByMerchantIdAndStan(request.merchantId(), request.stan())
                .orElseThrow(() -> e);
            return new Result(toResponse(sameOrConflict(other, request)), false);
        }
    }

    private Payment create(PspPaymentRequest request) {
        Payment p = new Payment();
        p.setPaymentId(UUID.randomUUID());
        p.setMerchantId(request.merchantId());
        p.setStan(request.stan());
        p.setPspTimestamp(request.pspTimestamp());
        p.setAmount(request.amount());
        p.setCurrency(request.currency());
        p.setMethod(request.method());
        if (request.method() == PaymentMethod.QR) {
            // IPS QR works only in dinars: the bank converts with its own rate (sequence 2, step 6)
            p.setAmountRsd(exchangeRates.toRsd(request.amount(), request.currency()));
        }
        p.setStatus(PaymentStatus.CREATED);
        p.setExpiresAt(Instant.now().plus(paymentTtl));
        return payments.saveAndFlush(p);
    }

    /** A repeated STAN must describe the same payment; anything else is refused (409). */
    private Payment sameOrConflict(Payment p, PspPaymentRequest request) {
        boolean same = p.getAmount().compareTo(request.amount()) == 0
            && p.getCurrency().equals(request.currency())
            && p.getMethod() == request.method();
        if (!same) {
            throw BankException.stanConflict();
        }
        return p;
    }

    /** PAYMENT_URL is not stored (ER model): it is the card form or the QR page address + PAYMENT_ID. */
    private PspPaymentResponse toResponse(Payment p) {
        String page = p.getMethod() == PaymentMethod.QR ? qrPageUrl : paymentFormUrl;
        return new PspPaymentResponse(p.getPaymentId(), page + "/" + p.getPaymentId(), p.getExpiresAt());
    }
}
