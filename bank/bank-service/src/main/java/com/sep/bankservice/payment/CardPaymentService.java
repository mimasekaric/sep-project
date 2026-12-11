package com.sep.bankservice.payment;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Optional;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sep.bankservice.account.Account;
import com.sep.bankservice.account.AccountRepository;
import com.sep.bankservice.account.Card;
import com.sep.bankservice.account.CardHasher;
import com.sep.bankservice.account.CardRepository;
import com.sep.bankservice.exchangerate.ExchangeRateRepository;

/**
 * Card payment at the bank (spec step 5): checks the card, checks the funds with the account locked,
 * reserves the funds. Reserving completes the purchase (spec note: no clearing and settlement).
 */
@Service
public class CardPaymentService {

    private static final Logger log = LoggerFactory.getLogger(CardPaymentService.class);
    /** Security relevant events (PCI DSS 10): never card data. */
    private static final Logger audit = LoggerFactory.getLogger("AUDIT");
    private static final DateTimeFormatter MM_YY = DateTimeFormatter.ofPattern("MM/yy");
    private static final String BANK_CURRENCY = "RSD";

    private final PaymentRepository payments;
    private final CardRepository cards;
    private final AccountRepository accounts;
    private final ExchangeRateRepository rates;
    private final CardHasher cardHasher;
    private final BCryptPasswordEncoder bcrypt = new BCryptPasswordEncoder();
    private final String pspReturnUrl;

    public CardPaymentService(PaymentRepository payments, CardRepository cards, AccountRepository accounts,
                              ExchangeRateRepository rates, CardHasher cardHasher,
                              @Value("${bank.psp-return-url}") String pspReturnUrl) {
        this.payments = payments;
        this.cards = cards;
        this.accounts = accounts;
        this.rates = rates;
        this.cardHasher = cardHasher;
        this.pspReturnUrl = pspReturnUrl;
    }

    /** One database transaction: the payment row and the buyer's account stay locked until the end. */
    @Transactional
    public PaymentResultResponse pay(UUID paymentId, CardPaymentRequest card) {
        // 1. one form = one attempt (spec 4d): a parallel request waits here, then sees the final status
        Payment payment = payments.findForUpdate(paymentId).orElseThrow(BankException::paymentNotFound);
        if (payment.getStatus() != PaymentStatus.CREATED) {
            throw BankException.paymentAlreadyProcessed();
        }

        // 2. the form is valid only until expires_at (spec 4d)
        if (payment.getExpiresAt().isBefore(Instant.now())) {
            return finish(payment, PaymentStatus.EXPIRED, "FORM_EXPIRED");
        }

        // 3. the same checks as the form, again on the server (spec 4b, 4c)
        if (!luhnValid(card.pan())) {
            return finish(payment, PaymentStatus.DECLINED, "LUHN");
        }
        YearMonth validThru = YearMonth.parse(card.expiry(), MM_YY);
        if (validThru.isBefore(YearMonth.now())) {
            return finish(payment, PaymentStatus.DECLINED, "CARD_EXPIRED");
        }

        // 4. the card: found by the hash of the PAN, then expiry, holder name and CVV must match
        Optional<Card> found = cards.findByPanHash(cardHasher.hashPan(card.pan()));
        if (found.isEmpty()) {
            return finish(payment, PaymentStatus.DECLINED, "UNKNOWN_CARD");
        }
        Card c = found.get();
        boolean matches = c.getExpiryDate().equals(card.expiry())
            && c.getHolderName().equalsIgnoreCase(card.cardHolderName().trim())
            && bcrypt.matches(card.securityCode(), c.getCvvHash());
        if (!matches) {
            return finish(payment, PaymentStatus.DECLINED, "CARD_DATA_MISMATCH");
        }

        // 5. funds, with the buyer's account locked (spec case 8)
        Account account = accounts.findForUpdate(c.getAccount().getId()).orElseThrow();
        BigDecimal charge = convert(payment.getAmount(), payment.getCurrency(), account.getCurrency());
        if (account.getBalance().compareTo(charge) < 0) {
            return finish(payment, PaymentStatus.DECLINED, "INSUFFICIENT_FUNDS");
        }

        // 6. reservation: the money leaves the buyer's balance for this payment.
        //    The merchant's account is NOT updated here (PLAN.md: 2000 parallel payments, one row).
        account.setBalance(account.getBalance().subtract(charge));
        payment.setPayerAccount(account);
        return finish(payment, PaymentStatus.RESERVED, "OK");
    }

    /** Final status + GLOBAL_TRANSACTION_ID + ACQUIRER_TIMESTAMP (spec step 5) and an audit entry. */
    private PaymentResultResponse finish(Payment payment, PaymentStatus status, String reason) {
        payment.setStatus(status);
        payment.setGlobalTransactionId("GTX-" + UUID.randomUUID());
        payment.setAcquirerTimestamp(Instant.now());
        audit.info("event.action=card-payment event.outcome={} reason={} payment.id={} merchant.id={} stan={}",
            status == PaymentStatus.RESERVED ? "success" : "failure", reason,
            payment.getPaymentId(), payment.getMerchantId(), payment.getStan());
        return new PaymentResultResponse(status, pspReturnUrl + "/" + payment.getPaymentId());
    }

    /** Amount in the account's currency through RSD, with the bank's rate (ER: kursna_lista). */
    private BigDecimal convert(BigDecimal amount, String from, String to) {
        if (from.equals(to)) {
            return amount;
        }
        BigDecimal inRsd = amount.multiply(rateToRsd(from));
        return inRsd.divide(rateToRsd(to), 2, RoundingMode.HALF_UP);
    }

    private BigDecimal rateToRsd(String currency) {
        if (BANK_CURRENCY.equals(currency)) {
            return BigDecimal.ONE;
        }
        return rates.findFirstByIdCurrencyOrderByIdRateDateDesc(currency)
            .orElseThrow(() -> new IllegalStateException("No exchange rate for " + currency))
            .getRate();
    }

    /**
     * Luhn formula (spec 4b), checked again on the server: the form in the browser can be bypassed.
     * From the right, every second digit is doubled (minus 9 if greater than 9); the sum must end in 0.
     */
    private static boolean luhnValid(String pan) {
        int sum = 0;
        boolean doubleIt = false;
        for (int i = pan.length() - 1; i >= 0; i--) {
            int digit = pan.charAt(i) - '0';
            if (doubleIt) {
                digit *= 2;
                if (digit > 9) {
                    digit -= 9;
                }
            }
            sum += digit;
            doubleIt = !doubleIt;
        }
        return sum % 10 == 0;
    }
}
