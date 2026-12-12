package com.sep.clientservice.merchant;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * A setting a payment method needs from every merchant (e.g. CARD: the bank MERCHANT_ID).
 * Defined by the super admin, so a new plug-in needs no schema or code change in the PSP.
 */
@Entity
@Table(name = "payment_method_field")
@Getter
@Setter
@NoArgsConstructor
public class PaymentMethodField {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "payment_method_id")
    private PaymentMethod paymentMethod;

    /** Name the plug-in reads (e.g. bankMerchantId). */
    @Column(name = "field_key", nullable = false)
    private String fieldKey;

    /** Name shown in the Dashboard. */
    @Column(nullable = false)
    private String label;

    @Column(nullable = false)
    private boolean required;

    /** The value is stored encrypted and never shown again (e.g. an API secret of the provider). */
    @Column(nullable = false)
    private boolean secret;

    /** Read by the plug-in code, so it cannot be removed (see V4 migration). */
    @Column(nullable = false)
    private boolean locked;
}
