package com.sep.bankservice.mobile;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sep.bankservice.account.Account;
import com.sep.bankservice.account.AccountRepository;
import com.sep.bankservice.merchant.Merchant;
import com.sep.bankservice.merchant.MerchantRepository;
import com.sep.bankservice.payment.BankException;
import com.sep.bankservice.payment.Payment;
import com.sep.bankservice.payment.PaymentMethod;
import com.sep.bankservice.payment.PaymentRepository;
import com.sep.bankservice.payment.PaymentStatus;
import com.sep.bankservice.qr.IpsQrParser;
import com.sep.bankservice.qr.IpsQrValidator;

/**
 * Paying a scanned IPS QR code in the mobile app (sequence 2, steps 9-11): the code is validated by the NBS rules,
 * the payment is found by the payee's account (tag R) and the STAN in the reference (tag RO), and the money comes
 * from the logged-in customer's RSD account. The amount in the code must match the payment, so a changed code
 * cannot pay less.
 */
@Service
public class MobileQrService {

    private static final Logger audit = LoggerFactory.getLogger("AUDIT");
    private static final String RSD = "RSD";

    private final IpsQrValidator validator;
    private final MerchantRepository merchants;
    private final PaymentRepository payments;
    private final AccountRepository accounts;

    public MobileQrService(IpsQrValidator validator, MerchantRepository merchants, PaymentRepository payments,
                           AccountRepository accounts) {
        this.validator = validator;
        this.merchants = merchants;
        this.payments = payments;
        this.accounts = accounts;
    }

    /** What the app shows before the customer confirms (nothing is changed yet). */
    public record QrPreview(UUID paymentId, String payeeName, String payeeAccount, BigDecimal amountRsd,
                            String purpose, String payerAccount, BigDecimal payerBalance) {
    }

    /** status RESERVED = paid; DECLINED or EXPIRED otherwise. */
    public record QrPayResult(PaymentStatus status, BigDecimal amountRsd, BigDecimal balance) {
    }

    @Transactional(readOnly = true)
    public QrPreview preview(Long customerId, String qrText) {
        Payment p = findPayment(qrText);
        checkOpen(p);
        Merchant merchant = merchants.findByMerchantId(p.getMerchantId()).orElseThrow(BankException::unknownMerchant);
        Account payer = rsdAccount(customerId);
        return new QrPreview(p.getPaymentId(), merchant.getAccount().getCustomer().getName(),
            merchant.getAccount().getAccountNumber(), p.getAmountRsd(), IpsQrParser.parse(qrText).get("S"),
            payer.getAccountNumber(), payer.getBalance());
    }

    /** One database transaction: the payment and the customer's account stay locked until the end. */
    @Transactional
    public QrPayResult pay(Long customerId, String qrText) {
        Payment found = findPayment(qrText);
        // 1. one code = one payment: a second scan (or two phones at once) waits here, then sees it is paid
        Payment payment = payments.findForUpdate(found.getPaymentId()).orElseThrow(BankException::paymentNotFound);
        if (payment.getStatus() != PaymentStatus.CREATED) {
            throw BankException.paymentAlreadyProcessed();
        }
        Account payer = rsdAccount(customerId);
        if (payment.getExpiresAt().isBefore(Instant.now())) {
            return finish(payment, PaymentStatus.EXPIRED, "QR_EXPIRED", customerId, payer.getBalance());
        }
        // 2. funds, with the customer's account locked (spec case 8): two payments from the same account at the
        //    same moment are done one after the other, so the money cannot be spent twice
        Account account = accounts.findForUpdate(payer.getId()).orElseThrow();
        if (account.getBalance().compareTo(payment.getAmountRsd()) < 0) {
            return finish(payment, PaymentStatus.DECLINED, "INSUFFICIENT_FUNDS", customerId, account.getBalance());
        }
        // 3. reservation, like a card payment: the money leaves the customer's balance for this payment.
        //    The merchant's account is not updated here (the same rule as CardPaymentService).
        account.setBalance(account.getBalance().subtract(payment.getAmountRsd()));
        payment.setPayerAccount(account);
        return finish(payment, PaymentStatus.RESERVED, "OK", customerId, account.getBalance());
    }

    public List<Account> accountsOf(Long customerId) {
        return accounts.findByCustomerIdOrderById(customerId);
    }

    /** The payment a QR code belongs to; any problem with the code is a 400 INVALID_QR. */
    private Payment findPayment(String qrText) {
        if (qrText == null || !validator.validate(qrText).isEmpty()) {
            throw BankException.invalidQr("This is not a valid IPS QR code");
        }
        Map<String, String> tags = IpsQrParser.parse(qrText);
        Merchant merchant = merchants.findByAccountAccountNumber(tags.get("R"))
            .orElseThrow(() -> BankException.invalidQr("The payee is not a merchant of this bank"));

        // RO = "97" + 2 control digits + STAN (QrPaymentService.reference)
        String reference = tags.get("RO");
        if (reference == null || !reference.startsWith("97") || reference.length() < 5) {
            throw BankException.invalidQr("The code has no payment reference of this bank");
        }
        Long stan = Long.valueOf(reference.substring(4));
        Payment p = payments.findByMerchantIdAndStan(merchant.getMerchantId(), stan)
            .filter(payment -> payment.getMethod() == PaymentMethod.QR)
            .orElseThrow(() -> BankException.invalidQr("Unknown payment"));

        // I = "RSD351,60": must be exactly the amount of the payment
        BigDecimal amount = new BigDecimal(tags.get("I").substring(3).replace(',', '.'));
        if (amount.compareTo(p.getAmountRsd()) != 0) {
            throw BankException.invalidQr("The amount in the code does not match the payment");
        }
        return p;
    }

    private static void checkOpen(Payment p) {
        if (p.getStatus() != PaymentStatus.CREATED) {
            throw BankException.paymentAlreadyProcessed();
        }
        if (p.getExpiresAt().isBefore(Instant.now())) {
            throw BankException.paymentExpired();
        }
    }

    /** The customer pays from their dinar account (IPS is only in RSD). */
    private Account rsdAccount(Long customerId) {
        return accounts.findByCustomerIdOrderById(customerId).stream()
            .filter(a -> RSD.equals(a.getCurrency()))
            .findFirst()
            .orElseThrow(() -> BankException.invalidQr("You have no dinar account to pay from"));
    }

    /** Final status + GLOBAL_TRANSACTION_ID + ACQUIRER_TIMESTAMP, as for a card payment, and an audit entry. */
    private QrPayResult finish(Payment payment, PaymentStatus status, String reason, Long customerId,
                               BigDecimal balance) {
        payment.setStatus(status);
        payment.setGlobalTransactionId("GTX-" + UUID.randomUUID());
        payment.setAcquirerTimestamp(Instant.now());
        audit.info("event.action=qr-payment event.outcome={} reason={} user.id={} payment.id={} merchant.id={} stan={}",
            status == PaymentStatus.RESERVED ? "success" : "failure", reason, customerId,
            payment.getPaymentId(), payment.getMerchantId(), payment.getStan());
        return new QrPayResult(status, payment.getAmountRsd(), balance);
    }
}
