package com.sep.bankservice.mobile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.sep.bankservice.account.Account;
import com.sep.bankservice.account.AccountRepository;
import com.sep.bankservice.customer.BankCustomer;
import com.sep.bankservice.merchant.Merchant;
import com.sep.bankservice.merchant.MerchantRepository;
import com.sep.bankservice.payment.BankException;
import com.sep.bankservice.payment.Payment;
import com.sep.bankservice.payment.PaymentMethod;
import com.sep.bankservice.payment.PaymentRepository;
import com.sep.bankservice.payment.PaymentStatus;
import com.sep.bankservice.qr.IpsQrValidator;

class MobileQrServiceTest {

    /** A valid code for STAN 900001 (reference 97 + 90 + 900001), 351.60 RSD to Online Parking. */
    private static final String QR = "K:PR|V:01|C:1|R:265000100000000681|N:Online Parking d.o.o.|I:RSD351,60|SF:221"
        + "|S:Payment 900001|RO:9790900001";
    private static final Long MARKO = 1L;

    private final MerchantRepository merchants = mock(MerchantRepository.class);
    private final PaymentRepository payments = mock(PaymentRepository.class);
    private final AccountRepository accounts = mock(AccountRepository.class);
    private final MobileQrService service = new MobileQrService(new IpsQrValidator(), merchants, payments, accounts);

    private Payment payment;
    private Account markoAccount;

    @BeforeEach
    void setUp() {
        BankCustomer parking = new BankCustomer();
        parking.setName("Online Parking d.o.o.");
        Account parkingAccount = new Account();
        parkingAccount.setCustomer(parking);
        parkingAccount.setAccountNumber("265000100000000681");
        Merchant merchant = new Merchant();
        merchant.setMerchantId("ACQ-100001");
        merchant.setAccount(parkingAccount);

        payment = new Payment();
        payment.setPaymentId(UUID.randomUUID());
        payment.setMerchantId("ACQ-100001");
        payment.setStan(900001L);
        payment.setAmountRsd(new BigDecimal("351.60"));
        payment.setMethod(PaymentMethod.QR);
        payment.setStatus(PaymentStatus.CREATED);
        payment.setExpiresAt(Instant.now().plusSeconds(600));

        markoAccount = new Account();
        markoAccount.setId(1L);
        markoAccount.setAccountNumber("265000100000000196");
        markoAccount.setCurrency("RSD");
        markoAccount.setBalance(new BigDecimal("50000.00"));

        when(merchants.findByAccountAccountNumber("265000100000000681")).thenReturn(Optional.of(merchant));
        when(merchants.findByMerchantId("ACQ-100001")).thenReturn(Optional.of(merchant));
        when(payments.findByMerchantIdAndStan("ACQ-100001", 900001L)).thenReturn(Optional.of(payment));
        when(payments.findForUpdate(payment.getPaymentId())).thenReturn(Optional.of(payment));
        when(accounts.findByCustomerIdOrderById(MARKO)).thenReturn(List.of(markoAccount));
        when(accounts.findForUpdate(1L)).thenReturn(Optional.of(markoAccount));
    }

    @Test
    void payingMovesTheMoneyFromTheLoggedInCustomer() {
        MobileQrService.QrPayResult result = service.pay(MARKO, QR);

        assertEquals(PaymentStatus.RESERVED, result.status());
        assertEquals(new BigDecimal("49648.40"), markoAccount.getBalance());
        assertEquals(markoAccount, payment.getPayerAccount());
        assertEquals(PaymentStatus.RESERVED, payment.getStatus());
    }

    @Test
    void notEnoughMoneyDeclinesThePayment() {
        markoAccount.setBalance(new BigDecimal("100.00"));

        assertEquals(PaymentStatus.DECLINED, service.pay(MARKO, QR).status());
        assertEquals(new BigDecimal("100.00"), markoAccount.getBalance());
    }

    @Test
    void aCodeWithAChangedAmountIsRejected() {
        String cheaper = QR.replace("I:RSD351,60", "I:RSD1,00");
        BankException e = assertThrows(BankException.class, () -> service.pay(MARKO, cheaper));
        assertEquals("INVALID_QR", e.getCode());
        assertEquals(PaymentStatus.CREATED, payment.getStatus());
    }

    @Test
    void aCodeCanBePaidOnlyOnce() {
        service.pay(MARKO, QR);
        BankException e = assertThrows(BankException.class, () -> service.pay(MARKO, QR));
        assertEquals("PAYMENT_ALREADY_PROCESSED", e.getCode());
    }

    @Test
    void textThatIsNotAnIpsCodeIsRejected() {
        BankException e = assertThrows(BankException.class, () -> service.preview(MARKO, "https://example.com"));
        assertEquals("INVALID_QR", e.getCode());
    }
}
