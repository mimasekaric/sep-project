package com.sep.bankservice.qr;

import java.time.Instant;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sep.bankservice.account.Account;
import com.sep.bankservice.merchant.Merchant;
import com.sep.bankservice.merchant.MerchantRepository;
import com.sep.bankservice.payment.BankException;
import com.sep.bankservice.payment.Payment;
import com.sep.bankservice.payment.PaymentMethod;
import com.sep.bankservice.payment.PaymentRepository;
import com.sep.bankservice.payment.PaymentStatus;

/**
 * The QR code of a QR payment (sequence 2, steps 6-8): the merchant's account and name, the amount in RSD and a
 * reference that identifies the payment. The mobile bank app later finds the payment by the account (tag R) and
 * the STAN inside the reference (tag RO).
 */
@Service
public class QrPaymentService {

    /** 221 = trade in goods and services, final consumption (NBS payment codes). */
    static final String PAYMENT_CODE = "221";

    private final PaymentRepository payments;
    private final MerchantRepository merchants;
    private final IpsQrGenerator generator;
    private final String pspReturnUrl;

    public QrPaymentService(PaymentRepository payments, MerchantRepository merchants, IpsQrGenerator generator,
                            @Value("${bank.psp-return-url}") String pspReturnUrl) {
        this.payments = payments;
        this.merchants = merchants;
        this.generator = generator;
        this.pspReturnUrl = pspReturnUrl;
    }

    @Transactional(readOnly = true)
    public QrPageResponse page(UUID paymentId) {
        Payment p = payments.findById(paymentId)
            .filter(payment -> payment.getMethod() == PaymentMethod.QR)
            .orElseThrow(BankException::paymentNotFound);
        Merchant merchant = merchants.findByMerchantId(p.getMerchantId()).orElseThrow(BankException::unknownMerchant);
        Account account = merchant.getAccount();
        String payeeName = account.getCustomer().getName();

        String qrText = generator.generate(new IpsQrData(account.getAccountNumber(), payeeName, p.getAmountRsd(),
            PAYMENT_CODE, "Payment " + p.getStan(), reference(p.getStan())));

        PaymentStatus status = statusOf(p);
        String returnUrl = status == PaymentStatus.CREATED ? null : pspReturnUrl + "/" + p.getPaymentId();
        return new QrPageResponse(p.getPaymentId(), status, qrText, payeeName, account.getAccountNumber(),
            p.getAmountRsd(), p.getAmount(), p.getCurrency(), p.getExpiresAt(), returnUrl);
    }

    /** Tag RO: model 97 with the STAN, e.g. STAN 104233 -> "97" + "xx104233" (xx = control number). */
    static String reference(Long stan) {
        return "97" + IpsQrValidator.model97Reference(String.valueOf(stan));
    }

    /** A code nobody paid in time is shown as expired (the PSP status check also saves it as EXPIRED). */
    static PaymentStatus statusOf(Payment p) {
        if (p.getStatus() == PaymentStatus.CREATED && p.getExpiresAt().isBefore(Instant.now())) {
            return PaymentStatus.EXPIRED;
        }
        return p.getStatus();
    }
}
