package com.sep.bankservice.payment;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import com.sep.bankservice.account.Account;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * A payment requested by the PSP. Unique per (merchantId, stan).
 */
@Entity
@Table(name = "payment")
@Getter
@Setter
@NoArgsConstructor
public class Payment {
    /** PAYMENT_ID - one payment per PAYMENT_URL / QR code. */
    @Id
    private UUID paymentId;

    /** MERCHANT_ID (merchant.merchant_id). */
    @Column(nullable = false)
    private String merchantId;

    @Column(nullable = false)
    private Long stan;

    @Column(nullable = false)
    private Instant pspTimestamp;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 3)
    private String currency;

    /** QR (IPS) payments: amount converted to RSD with the bank's rate. */
    @Column(precision = 14, scale = 2)
    private BigDecimal amountRsd;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PaymentMethod method;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PaymentStatus status;

    @Column(unique = true)
    private String globalTransactionId;

    private Instant acquirerTimestamp;

    /** Payment form / QR code validity. */
    @Column(nullable = false)
    private Instant expiresAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "payer_account_id")
    private Account payerAccount;
}
