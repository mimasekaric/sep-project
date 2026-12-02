package com.sep.transactionservice.transaction;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * A payment transaction initialized by a PSP client. Unique per (merchantId, merchantOrderId).
 */
@Entity
@Table(name = "payment_transaction")
@Getter
@Setter
@NoArgsConstructor
public class PaymentTransaction {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Used in checkout URLs instead of the sequential id. */
    @Column(nullable = false, unique = true)
    private UUID publicId;

    /** MERCHANT_ID (merchant.merchant_id in client-service). */
    @Column(nullable = false)
    private String merchantId;

    @Column(nullable = false)
    private String merchantOrderId;

    @Column(nullable = false)
    private Instant merchantTimestamp;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 3)
    private String currency;

    /** Plug-in code chosen by the buyer (CARD, QR, PAYPAL, CRYPTO, ...). */
    private String paymentMethod;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TransactionStatus status;

    /** System Trace Audit Number (bank payments). */
    @Column(unique = true)
    private Long stan;

    private Instant pspTimestamp;

    /** PAYMENT_ID returned by the bank. */
    private String paymentId;

    private String globalTransactionId;

    private Instant acquirerTimestamp;

    /** Abandoned payments expire (spec case 3). */
    @Column(nullable = false)
    private Instant expiresAt;

    @Version
    private int version;
}
