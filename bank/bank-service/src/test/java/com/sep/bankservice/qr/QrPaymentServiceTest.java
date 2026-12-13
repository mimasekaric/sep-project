package com.sep.bankservice.qr;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.sep.bankservice.account.Account;
import com.sep.bankservice.customer.BankCustomer;
import com.sep.bankservice.merchant.Merchant;
import com.sep.bankservice.merchant.MerchantRepository;
import com.sep.bankservice.payment.Payment;
import com.sep.bankservice.payment.PaymentMethod;
import com.sep.bankservice.payment.PaymentRepository;
import com.sep.bankservice.payment.PaymentStatus;

class QrPaymentServiceTest {

    private final PaymentRepository payments = mock(PaymentRepository.class);
    private final MerchantRepository merchants = mock(MerchantRepository.class);
    private final IpsQrValidator validator = new IpsQrValidator();
    private final QrPaymentService service = new QrPaymentService(payments, merchants,
        new IpsQrGenerator(validator), "https://localhost:4201/result");

    private Payment payment;

    @BeforeEach
    void setUp() {
        BankCustomer customer = new BankCustomer();
        customer.setName("Online Parking d.o.o.");
        Account account = new Account();
        account.setCustomer(customer);
        account.setAccountNumber("265000100000000681");
        Merchant merchant = new Merchant();
        merchant.setMerchantId("ACQ-100001");
        merchant.setAccount(account);

        payment = new Payment();
        payment.setPaymentId(UUID.randomUUID());
        payment.setMerchantId("ACQ-100001");
        payment.setStan(104233L);
        payment.setAmount(new BigDecimal("3.00"));
        payment.setCurrency("EUR");
        payment.setAmountRsd(new BigDecimal("351.60"));
        payment.setMethod(PaymentMethod.QR);
        payment.setStatus(PaymentStatus.CREATED);
        payment.setExpiresAt(Instant.now().plusSeconds(600));

        when(payments.findById(payment.getPaymentId())).thenReturn(Optional.of(payment));
        when(merchants.findByMerchantId("ACQ-100001")).thenReturn(Optional.of(merchant));
    }

    @Test
    void referenceIsAValidModel97NumberWithTheStan() {
        String reference = QrPaymentService.reference(104233L);
        assertTrue(reference.startsWith("97"));
        assertTrue(reference.endsWith("104233"));
        assertTrue(IpsQrValidator.model97Ok(reference.substring(2)));
    }

    @Test
    void pageHasAValidQrCodeWithTheMerchantAccountAndAmountInRsd() {
        QrPageResponse page = service.page(payment.getPaymentId());

        assertEquals(PaymentStatus.CREATED, page.status());
        assertTrue(validator.validate(page.qrText()).isEmpty(), "QR code must pass the NBS rules");
        assertTrue(page.qrText().contains("|R:265000100000000681|"));
        assertTrue(page.qrText().contains("|N:Online Parking d.o.o.|"));
        assertTrue(page.qrText().contains("|I:RSD351,60|"));
        assertTrue(page.qrText().contains("|RO:97"));
        assertNull(page.returnUrl(), "no return link while the buyer still has to pay");
    }

    @Test
    void finishedPaymentHasTheReturnLinkToThePsp() {
        payment.setStatus(PaymentStatus.RESERVED);
        QrPageResponse page = service.page(payment.getPaymentId());
        assertEquals("https://localhost:4201/result/" + payment.getPaymentId(), page.returnUrl());
    }

    @Test
    void unpaidCodeAfterItsExpiryIsShownAsExpired() {
        payment.setExpiresAt(Instant.now().minusSeconds(1));
        assertEquals(PaymentStatus.EXPIRED, service.page(payment.getPaymentId()).status());
    }
}
