package com.sep.transactionservice.paypal;

import com.sep.transactionservice.transaction.PaymentTransaction;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * PayPal specific data of a transaction.
 */
@Entity
@Table(name = "paypal_details")
@Getter
@Setter
@NoArgsConstructor
public class PaypalDetails {
    @Id
    private Long transactionId;

    @MapsId
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "transaction_id")
    private PaymentTransaction transaction;

    @Column(nullable = false, unique = true)
    private String paypalOrderId;

    /** Needed for refunds. */
    private String captureId;
}
