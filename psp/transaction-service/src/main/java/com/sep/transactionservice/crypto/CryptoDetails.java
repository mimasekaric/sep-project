package com.sep.transactionservice.crypto;

import java.math.BigDecimal;
import java.time.Instant;

import com.sep.transactionservice.transaction.PaymentTransaction;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Cryptocurrency specific data of a transaction.
 */
@Entity
@Table(name = "crypto_details")
@Getter
@Setter
@NoArgsConstructor
public class CryptoDetails {
    @Id
    private Long transactionId;

    @MapsId
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "transaction_id")
    private PaymentTransaction transaction;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private CryptoCurrency currency;

    /** Unique wallet address for this transaction. */
    @Column(nullable = false, unique = true)
    private String address;

    @Column(nullable = false, precision = 24, scale = 8)
    private BigDecimal cryptoAmount;

    @Column(nullable = false)
    private Instant validUntil;

    private String txHash;
}
