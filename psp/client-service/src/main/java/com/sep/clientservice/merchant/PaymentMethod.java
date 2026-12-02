package com.sep.clientservice.merchant;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * A payment method provided by a PSP plug-in.
 */
@Entity
@Table(name = "payment_method")
@Getter
@Setter
@NoArgsConstructor
public class PaymentMethod {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Plug-in code (CARD, QR, PAYPAL, CRYPTO, ...). A String, not an enum: new plug-ins need no code change here. */
    @Column(nullable = false, unique = true)
    private String code;
}
